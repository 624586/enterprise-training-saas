package com.saas.push.mq;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.saas.api.client.LearningClient;
import com.saas.api.dto.learning.AssignLessonDTO;
import com.saas.common.domain.R;
import com.saas.common.utils.TenantContext;
import com.saas.push.config.PushMqConfig;
import com.saas.push.domain.PushStatus;
import com.saas.push.domain.po.PushTask;
import com.saas.push.domain.po.PushTaskDetail;
import com.saas.push.mapper.PushTaskDetailMapper;
import com.saas.push.mapper.PushTaskMapper;
import com.saas.push.service.PushProgressStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 推送消息消费者。
 * <p>每个消费者并行处理一批明细，条件更新保证重复消息不会重复加计数。</p>
 * <p>单批处理流程：检查任务状态 → 逐条指派学习 → 对失败明细延迟重投 → 同步任务统计。
 * 暂停、撤回等人工操作通过周期性检查感知，不需要额外的控制通道。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PushMessageConsumer {

    /** 自动重试上限（含首次投递），超过后任务标记为失败 */
    private static final int MAX_AUTO_RETRY = 3;
    /** 每处理这么多条明细，检查一次任务是否已暂停或撤回 */
    private static final int STATE_CHECK_INTERVAL = 20;
    /** 任务暂停时，整批消息延迟多久后再次投递 */
    private static final long PAUSE_RETRY_DELAY_MS = 10_000L;
    /** 明细失败的重投间隔步长：第 n 次重投等待 n * 5 秒 */
    private static final long DETAIL_RETRY_STEP_MS = 5_000L;
    /** 消费异常的重投间隔步长：第 n 次重投等待 n * 10 秒 */
    private static final long EXCEPTION_RETRY_STEP_MS = 10_000L;
    /** 失败原因最多保存的字符数，避免超过明细表字段长度 */
    private static final int MAX_ERROR_LENGTH = 500;

    private final PushTaskMapper taskMapper;
    private final PushTaskDetailMapper detailMapper;
    private final LearningClient learningClient;
    private final PushTaskDispatcher dispatcher;
    private final PushProgressStore progressStore;

    @RabbitListener(queues = PushMqConfig.DISPATCH_QUEUE, concurrency = "${saas.push.consumer-concurrency:4}")
    public void consume(PushDispatchMessage message) {
        // 消息不完整时直接丢弃，避免后续空指针
        if (message == null || message.getTenantId() == null || message.getTaskId() == null
                || message.getDetailIds() == null || message.getDetailIds().isEmpty()) {
            return;
        }

        // 后续查询与更新都依赖租户上下文，必须在 finally 中清理，防止线程复用时串租户
        TenantContext.setTenant(message.getTenantId());
        try {
            dispatchBatch(message);
        } catch (Exception e) {
            log.error("推送消息消费异常, taskId={}, attempt={}", message.getTaskId(), message.getAttempt(), e);
            retryAfterException(message);
        } finally {
            TenantContext.removeTenant();
        }
    }

    /**
     * 处理一批明细。任务已撤回、删除或暂停时提前结束，不再指派学习。
     */
    private void dispatchBatch(PushDispatchMessage message) {
        Long tenantId = message.getTenantId();
        Long taskId = message.getTaskId();

        PushTask task = taskMapper.selectById(taskId);
        if (task == null || task.getStatus() == null || task.getStatus() == PushStatus.WITHDRAWN) {
            return;
        }
        // 暂停期间整批消息延迟重投，等待恢复后再处理
        if (task.getStatus() == PushStatus.PAUSED) {
            dispatcher.retryLater(message, PAUSE_RETRY_DELAY_MS);
            return;
        }
        if (task.getStatus() == PushStatus.PENDING) {
            taskMapper.updateStatus(tenantId, taskId, PushStatus.RUNNING);
        }

        List<Long> failedDetailIds = new ArrayList<>();
        int index = 0;
        for (Long detailId : message.getDetailIds()) {
            // 每隔固定条数检查任务状态，撤回或暂停后尽快停止处理
            if (index % STATE_CHECK_INTERVAL == 0 && stopIfTaskNotRunning(message)) {
                return;
            }
            index++;
            if (!processDetail(tenantId, task, detailId)) {
                failedDetailIds.add(detailId);
            }
        }

        scheduleDetailRetry(message, failedDetailIds);
        syncTaskState(tenantId, taskId);
    }

    /**
     * 检查任务的实时状态。
     * 任务被撤回或删除时同步统计并结束；任务被暂停时同步统计，并把整批消息延迟重投。
     *
     * @return true 表示任务已不可继续处理，当前批次应立即结束
     */
    private boolean stopIfTaskNotRunning(PushDispatchMessage message) {
        PushTask latest = taskMapper.selectById(message.getTaskId());
        if (latest == null || latest.getStatus() == PushStatus.WITHDRAWN) {
            syncTaskState(message.getTenantId(), message.getTaskId());
            return true;
        }
        if (latest.getStatus() == PushStatus.PAUSED) {
            syncTaskState(message.getTenantId(), message.getTaskId());
            dispatcher.retryLater(message, PAUSE_RETRY_DELAY_MS);
            return true;
        }
        return false;
    }

    /**
     * 处理单条明细：调用学习服务指派课程，并按结果更新明细与任务计数。
     * 明细已不处于待处理状态（如重复消费）时直接跳过。
     *
     * @return true 表示成功或无需处理，false 表示本次失败、需要参与自动重试
     */
    private boolean processDetail(Long tenantId, PushTask task, Long detailId) {
        PushTaskDetail detail = detailMapper.selectById(detailId);
        if (detail == null || detail.getStatus() == null || detail.getStatus() != PushStatus.DETAIL_PENDING) {
            return true;
        }
        try {
            AssignLessonDTO dto = new AssignLessonDTO();
            dto.setTenantId(tenantId);
            dto.setEmployeeId(detail.getEmployeeId());
            dto.setCourseId(task.getCourseId());
            dto.setPushTaskId(task.getId());
            dto.setDeadline(task.getDeadline());
            R<Long> result = learningClient.assign(dto);

            if (result == null || result.getCode() != 200) {
                String error = result == null ? "学习服务无响应" : result.getMsg();
                recordFailure(tenantId, task.getId(), detailId, error);
                return false;
            }

            // 条件更新返回 1 才累加计数，避免重复消费导致重复统计
            if (detailMapper.markSuccess(tenantId, detailId) == 1) {
                taskMapper.incSuccess(tenantId, task.getId());
                progressStore.incrementSuccess(tenantId, task.getId());
            }
            return true;
        } catch (Exception e) {
            log.warn("推送明细处理失败, taskId={}, detailId={}, error={}", task.getId(), detailId, e.getMessage());
            recordFailure(tenantId, task.getId(), detailId, e.getMessage());
            return false;
        }
    }

    /**
     * 记录明细失败。
     * 条件更新返回 1 才累加任务与进度的失败数，保证重复消费时不会重复计数。
     */
    private void recordFailure(Long tenantId, Long taskId, Long detailId, String error) {
        if (detailMapper.markFail(tenantId, detailId, truncate(error)) == 1) {
            taskMapper.incFail(tenantId, taskId);
            progressStore.incrementFail(tenantId, taskId);
        }
    }

    /**
     * 对本批次失败的明细安排重投。
     * 已达到自动重试上限时不再重投，这些明细保持失败状态等待人工重推。
     */
    private void scheduleDetailRetry(PushDispatchMessage message, List<Long> failedDetailIds) {
        if (failedDetailIds.isEmpty()) {
            return;
        }
        int attempt = currentAttempt(message);
        if (attempt + 1 >= MAX_AUTO_RETRY) {
            return;
        }

        resetFailed(message.getTenantId(), failedDetailIds);
        PushDispatchMessage retryMessage = PushDispatchMessage.builder()
                .tenantId(message.getTenantId())
                .taskId(message.getTaskId())
                .detailIds(failedDetailIds)
                .attempt(attempt + 1)
                .build();
        dispatcher.retryLater(retryMessage, (attempt + 1) * DETAIL_RETRY_STEP_MS);
    }

    /**
     * 处理消费过程中的未预期异常：未达到重试上限则延迟重投整条消息，否则把任务标记为失败。
     */
    private void retryAfterException(PushDispatchMessage message) {
        int attempt = currentAttempt(message);
        if (attempt + 1 < MAX_AUTO_RETRY) {
            message.setAttempt(attempt + 1);
            dispatcher.retryLater(message, (attempt + 1) * EXCEPTION_RETRY_STEP_MS);
            return;
        }
        taskMapper.updateStatus(message.getTenantId(), message.getTaskId(), PushStatus.FAILED);
    }

    /** 读取消息已投递的次数。首次投递时 attempt 为空，按 0 处理。 */
    private int currentAttempt(PushDispatchMessage message) {
        if (message.getAttempt() == null) {
            return 0;
        }
        return message.getAttempt();
    }

    private void resetFailed(Long tenantId, List<Long> detailIds) {
        for (Long detailId : detailIds) {
            detailMapper.resetFailed(tenantId, detailId);
        }
    }

    /**
     * 根据明细统计结果同步任务的计数、状态，并刷新进度缓存。
     * 暂停和撤回是人工操作的结果，统计同步时不能覆盖它们。
     */
    private void syncTaskState(Long tenantId, Long taskId) {
        PushTask task = taskMapper.selectById(taskId);
        if (task == null) {
            return;
        }
        long success = countByStatus(taskId, PushStatus.DETAIL_SUCCESS);
        long fail = countByStatus(taskId, PushStatus.DETAIL_FAIL);
        long pending = countByStatus(taskId, PushStatus.DETAIL_PENDING);
        long withdrawn = countByStatus(taskId, PushStatus.DETAIL_WITHDRAWN);

        int status = task.getStatus();
        if (status != PushStatus.PAUSED && status != PushStatus.WITHDRAWN) {
            // 没有待处理明细即视为完成，否则仍在执行中
            if (pending == 0) {
                status = PushStatus.COMPLETED;
            } else {
                status = PushStatus.RUNNING;
            }
        }
        taskMapper.updateCounts(tenantId, taskId, success, fail, status);
        progressStore.sync(tenantId, taskId, task.getTotal(), success, fail, pending, withdrawn);
    }

    /** 统计任务下某个明细状态的数量。 */
    private long countByStatus(Long taskId, int status) {
        return detailMapper.selectCount(new LambdaQueryWrapper<PushTaskDetail>()
                .eq(PushTaskDetail::getPushTaskId, taskId)
                .eq(PushTaskDetail::getStatus, status));
    }

    /** 截断失败原因，空内容统一显示为“未知错误”。 */
    private String truncate(String message) {
        if (message == null || message.isEmpty()) {
            return "未知错误";
        }
        if (message.length() > MAX_ERROR_LENGTH) {
            return message.substring(0, MAX_ERROR_LENGTH);
        }
        return message;
    }
}
