package com.saas.push.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.client.MemberClient;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.push.domain.PushStatus;
import com.saas.push.domain.dto.PushFormDTO;
import com.saas.push.domain.po.PushTask;
import com.saas.push.domain.po.PushTaskDetail;
import com.saas.push.domain.vo.PushProgressVO;
import com.saas.push.domain.vo.PushTaskVO;
import com.saas.push.mapper.PushTaskDetailMapper;
import com.saas.push.mapper.PushTaskMapper;
import com.saas.push.mq.PushTaskDispatcher;
import com.saas.push.service.IPushTaskService;
import com.saas.push.service.PushProgressStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 推送任务业务实现。
 * <p>创建任务时只落库明细并在事务提交后投递 MQ，真正的分发由消费者异步完成。
 * 所有需要「事务提交后再执行」的动作都通过 {@link #afterCommit(Runnable)} 登记，
 * 避免消息先于数据提交被消费。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PushTaskServiceImpl extends ServiceImpl<PushTaskMapper, PushTask> implements IPushTaskService {

    /** 明细分批写入与分批查询的条数 */
    private static final int BATCH_SIZE = 500;

    private final MemberClient memberClient;
    private final PushTaskDetailMapper detailMapper;
    private final PushTaskDispatcher dispatcher;
    private final PushProgressStore progressStore;

    // ==================== 创建与查询 ====================

    @Override
    @Transactional
    public Long createTask(PushFormDTO dto) {
        Long tenantId = requireTenant();
        List<Long> employeeIds = resolveEmployees(tenantId, dto);
        if (employeeIds.isEmpty()) {
            throw new BizException("没有可推送的员工");
        }

        PushTask task = new PushTask()
                .setTenantId(tenantId)
                .setTitle(dto.getTitle())
                .setContentType(1)
                .setTargetType(dto.getTargetType() == null ? 1 : dto.getTargetType())
                .setTargetValue(resolveTargetValue(dto))
                .setCourseId(dto.getCourseId())
                .setDeadline(dto.getDeadline())
                .setRequired(Boolean.FALSE.equals(dto.getRequired()) ? 0 : 1)
                .setTotal(employeeIds.size())
                .setSuccess(0)
                .setFail(0)
                .setStatus(PushStatus.PENDING)
                .setCreateBy(UserContext.getUser());
        save(task);

        List<PushTaskDetail> details = buildDetails(tenantId, task.getId(), employeeIds);
        insertDetailsInBatches(details);

        List<Long> detailIds = new ArrayList<>();
        for (PushTaskDetail detail : details) {
            detailIds.add(detail.getId());
        }
        Long taskId = task.getId();
        afterCommit(() -> dispatchFirstTime(tenantId, taskId, task, detailIds));
        return taskId;
    }

    /** 为每个员工生成一条明细，员工 ID 去重，避免同一员工被推送两次。 */
    private List<PushTaskDetail> buildDetails(Long tenantId, Long taskId, List<Long> employeeIds) {
        List<PushTaskDetail> details = new ArrayList<>();
        List<Long> uniqueEmployeeIds = employeeIds.stream().distinct().collect(Collectors.toList());
        for (Long employeeId : uniqueEmployeeIds) {
            details.add(new PushTaskDetail()
                    .setId(IdWorker.getId())
                    .setTenantId(tenantId)
                    .setPushTaskId(taskId)
                    .setEmployeeId(employeeId)
                    .setStatus(PushStatus.DETAIL_PENDING));
        }
        return details;
    }

    /** 明细按 BATCH_SIZE 分批插入，避免一条 SQL 过大。 */
    private void insertDetailsInBatches(List<PushTaskDetail> details) {
        for (int start = 0; start < details.size(); start += BATCH_SIZE) {
            int end = Math.min(start + BATCH_SIZE, details.size());
            detailMapper.insertBatch(details.subList(start, end));
        }
    }

    /**
     * 事务提交后的首次投递。任何异常都会把任务标记为失败，
     * 这里不向上抛出，因为调用方事务已经提交，无法回滚。
     */
    private void dispatchFirstTime(Long tenantId, Long taskId, PushTask task, List<Long> detailIds) {
        try {
            progressStore.init(task);
            dispatcher.dispatch(tenantId, taskId, detailIds, 0);
        } catch (Exception e) {
            log.error("推送任务首次投递失败, taskId={}", taskId, e);
            baseMapper.updateStatus(tenantId, taskId, PushStatus.FAILED);
        }
    }

    @Override
    public PushProgressVO progress(Long taskId) {
        PushTask task = requireTask(taskId);
        Counts counts = counts(taskId);
        progressStore.sync(task.getTenantId(), taskId, task.getTotal(),
                counts.success, counts.fail, counts.pending, counts.withdrawn);

        PushProgressVO vo = new PushProgressVO();
        vo.setTaskId(taskId);
        vo.setTotal(task.getTotal());
        vo.setSuccess((int) counts.success);
        vo.setFail((int) counts.fail);
        vo.setPending((int) counts.pending);
        vo.setWithdrawn((int) counts.withdrawn);
        vo.setStatus(task.getStatus());

        // 完成率 = (成功 + 失败) / 总数，上限 100，总数为 0 时为 0
        int processed = vo.getSuccess() + vo.getFail();
        if (task.getTotal() == null || task.getTotal() == 0) {
            vo.setCompletionRate(0);
        } else {
            vo.setCompletionRate(Math.min(100, processed * 100 / task.getTotal()));
        }
        return vo;
    }

    @Override
    public PageDTO<PushTaskVO> pageTasks(PageQuery query) {
        Page<PushTask> page = lambdaQuery()
                .orderByDesc(PushTask::getCreateTime)
                .page(new Page<>(query.getPageNo(), query.getPageSize()));

        List<PushTaskVO> list = new ArrayList<>();
        for (PushTask task : page.getRecords()) {
            PushTaskVO vo = new PushTaskVO();
            BeanUtils.copyProperties(task, vo);
            list.add(vo);
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    // ==================== 状态流转 ====================

    @Override
    @Transactional
    public void pause(Long taskId) {
        PushTask task = requireTask(taskId);
        boolean pausable = task.getStatus() == PushStatus.PENDING || task.getStatus() == PushStatus.RUNNING;
        if (!pausable) {
            throw new BizException("当前任务状态不可暂停");
        }
        baseMapper.updateStatus(task.getTenantId(), taskId, PushStatus.PAUSED);
        syncProgress(task);
    }

    @Override
    @Transactional
    public void resume(Long taskId) {
        PushTask task = requireTask(taskId);
        if (task.getStatus() != PushStatus.PAUSED) {
            throw new BizException("当前任务未暂停");
        }
        baseMapper.updateStatus(task.getTenantId(), taskId, PushStatus.RUNNING);

        // 只重新投递仍待处理的明细，已成功或已失败的不再重复处理
        List<Long> pendingIds = pendingDetailIds(taskId);
        afterCommit(() -> dispatcher.dispatch(task.getTenantId(), taskId, pendingIds, 0));
    }

    @Override
    @Transactional
    public void withdraw(Long taskId) {
        PushTask task = requireTask(taskId);
        if (task.getStatus() == PushStatus.COMPLETED || task.getStatus() == PushStatus.WITHDRAWN) {
            throw new BizException("当前任务不可撤回");
        }
        detailMapper.markPendingWithdrawn(task.getTenantId(), taskId);
        baseMapper.updateStatus(task.getTenantId(), taskId, PushStatus.WITHDRAWN);
        syncProgress(task);
    }

    @Override
    @Transactional
    public int retry(Long taskId) {
        PushTask task = requireTask(taskId);
        if (task.getStatus() == PushStatus.WITHDRAWN) {
            throw new BizException("已撤回任务不能重推");
        }

        // 分批扫描待处理与失败的明细；失败明细先重置为待处理，再统一重新投递
        List<Long> retryIds = collectRetryDetailIds(task);
        baseMapper.updateStatus(task.getTenantId(), taskId, PushStatus.RUNNING);
        syncProgress(task);

        if (!retryIds.isEmpty()) {
            afterCommit(() -> dispatcher.dispatch(task.getTenantId(), taskId, retryIds, 0));
        }
        return retryIds.size();
    }

    /**
     * 按主键游标分批收集需要重推的明细 ID（待处理 + 失败）。
     * 失败明细会在这里被重置为待处理状态。
     */
    private List<Long> collectRetryDetailIds(PushTask task) {
        List<Long> retryIds = new ArrayList<>();
        long lastId = 0L;
        while (true) {
            List<PushTaskDetail> batch = detailMapper.selectList(new LambdaQueryWrapper<PushTaskDetail>()
                    .eq(PushTaskDetail::getPushTaskId, task.getId())
                    .in(PushTaskDetail::getStatus, PushStatus.DETAIL_PENDING, PushStatus.DETAIL_FAIL)
                    .gt(PushTaskDetail::getId, lastId)
                    .orderByAsc(PushTaskDetail::getId)
                    .last("limit " + BATCH_SIZE));
            if (batch.isEmpty()) {
                break;
            }
            for (PushTaskDetail detail : batch) {
                if (detail.getStatus() == PushStatus.DETAIL_FAIL) {
                    detailMapper.resetFailed(task.getTenantId(), detail.getId());
                }
                retryIds.add(detail.getId());
                lastId = detail.getId();
            }
        }
        return retryIds;
    }

    // ==================== 私有工具 ====================

    /**
     * 根据推送范围解析员工 ID 列表。
     * <ul>
     *   <li>targetType=3：直接使用请求中指定的员工 ID（名单推送）</li>
     *   <li>targetType=2：按部门取员工（部门推送）</li>
     *   <li>其他：全体员工</li>
     * </ul>
     */
    private List<Long> resolveEmployees(Long tenantId, PushFormDTO dto) {
        if (isTargetType(dto, 3)) {
            return dto.getEmployeeIds() == null ? new ArrayList<>() : dto.getEmployeeIds();
        }

        if (isTargetType(dto, 2)) {
            List<Long> employeeIds = new ArrayList<>();
            List<Long> departmentIds = dto.getDepartmentIds() == null ? new ArrayList<>() : dto.getDepartmentIds();
            for (Long departmentId : departmentIds) {
                R<List<Long>> result = memberClient.employeeIds(tenantId, departmentId);
                if (result == null || result.getCode() != 200 || result.getData() == null) {
                    throw new BizException("获取企业成员失败");
                }
                employeeIds.addAll(result.getData());
            }
            return employeeIds;
        }

        R<List<Long>> result = memberClient.employeeIds(tenantId, null);
        if (result == null || result.getCode() != 200 || result.getData() == null) {
            throw new BizException("获取企业成员失败");
        }
        return result.getData();
    }

    /** 记录推送目标值：部门推送记录部门 ID，名单推送记录逗号分隔的员工 ID，其他为空。 */
    private String resolveTargetValue(PushFormDTO dto) {
        if (isTargetType(dto, 2)) {
            return dto.getDepartmentIds() == null
                    ? null
                    : dto.getDepartmentIds().stream().map(String::valueOf).collect(Collectors.joining(","));
        }
        if (isTargetType(dto, 3) && dto.getEmployeeIds() != null) {
            return dto.getEmployeeIds().stream().map(String::valueOf).collect(Collectors.joining(","));
        }
        return null;
    }

    /** 判断推送范围类型是否匹配；targetType 为空时视为 null，不匹配任何类型。 */
    private boolean isTargetType(PushFormDTO dto, int expected) {
        return dto.getTargetType() != null && dto.getTargetType() == expected;
    }

    private List<Long> pendingDetailIds(Long taskId) {
        List<PushTaskDetail> pendingDetails = detailMapper.selectList(new LambdaQueryWrapper<PushTaskDetail>()
                .eq(PushTaskDetail::getPushTaskId, taskId)
                .eq(PushTaskDetail::getStatus, PushStatus.DETAIL_PENDING)
                .orderByAsc(PushTaskDetail::getId));
        List<Long> ids = new ArrayList<>();
        for (PushTaskDetail detail : pendingDetails) {
            ids.add(detail.getId());
        }
        return ids;
    }

    private PushTask requireTask(Long taskId) {
        PushTask task = getById(taskId);
        if (task == null) {
            throw new BizException("推送任务不存在");
        }
        return task;
    }

    private Long requireTenant() {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        return tenantId;
    }

    /** 统计任务下各状态明细数量，用于进度展示与 Redis 进度同步。 */
    private Counts counts(Long taskId) {
        long success = countDetailsByStatus(taskId, PushStatus.DETAIL_SUCCESS);
        long fail = countDetailsByStatus(taskId, PushStatus.DETAIL_FAIL);
        long pending = countDetailsByStatus(taskId, PushStatus.DETAIL_PENDING);
        long withdrawn = countDetailsByStatus(taskId, PushStatus.DETAIL_WITHDRAWN);
        return new Counts(success, fail, pending, withdrawn);
    }

    private long countDetailsByStatus(Long taskId, int status) {
        return detailMapper.selectCount(new LambdaQueryWrapper<PushTaskDetail>()
                .eq(PushTaskDetail::getPushTaskId, taskId)
                .eq(PushTaskDetail::getStatus, status));
    }

    /** 按当前计数同步 Redis 进度。 */
    private void syncProgress(PushTask task) {
        Counts counts = counts(task.getId());
        progressStore.sync(task.getTenantId(), task.getId(), task.getTotal(),
                counts.success, counts.fail, counts.pending, counts.withdrawn);
    }

    /** 注册事务提交后的回调；若当前不在事务中，Spring 会抛出异常，调用方需保证处于事务内。 */
    private void afterCommit(Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    /** 四种明细状态的计数结果。 */
    private static class Counts {
        private final long success;
        private final long fail;
        private final long pending;
        private final long withdrawn;

        private Counts(long success, long fail, long pending, long withdrawn) {
            this.success = success;
            this.fail = fail;
            this.pending = pending;
            this.withdrawn = withdrawn;
        }
    }
}
