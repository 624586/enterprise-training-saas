package com.saas.push.mq;

import com.saas.push.config.PushMqConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 推送任务消息投递器：负责把明细 ID 发送到 RabbitMQ。
 * <p>投递是异步的，真正的推送动作由 {@link PushMessageConsumer} 完成。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PushTaskDispatcher {

    /** 单条消息最多携带的明细数，避免消息体过大 */
    private static final int BATCH_SIZE = 500;

    /** 延迟消息的最短延迟（毫秒），过短的延迟没有意义 */
    private static final long MIN_RETRY_DELAY_MS = 1000L;

    private final RabbitTemplate rabbitTemplate;

    /**
     * 投递明细：先去掉空 ID，再按 BATCH_SIZE 拆成多条消息逐条发送。
     *
     * @param attempt 第几次投递，用于消费端判断是否继续自动重试
     */
    public void dispatch(Long tenantId, Long taskId, List<Long> detailIds, int attempt) {
        if (detailIds == null || detailIds.isEmpty()) {
            return;
        }
        List<Long> validIds = removeNulls(detailIds);
        for (int start = 0; start < validIds.size(); start += BATCH_SIZE) {
            int end = Math.min(start + BATCH_SIZE, validIds.size());
            PushDispatchMessage message = PushDispatchMessage.builder()
                    .tenantId(tenantId)
                    .taskId(taskId)
                    .detailIds(new ArrayList<>(validIds.subList(start, end)))
                    .attempt(attempt)
                    .build();
            sendToDispatchQueue(message);
        }
        log.info("推送消息已投递, taskId={}, details={}, attempt={}", taskId, validIds.size(), attempt);
    }

    /**
     * 延迟重投：消息进入重试交换机，经过 delayMs 后再回到分发队列。
     * 用于临时异常，或任务暂停期间等待恢复。
     */
    public void retryLater(PushDispatchMessage message, long delayMs) {
        long expirationMs = Math.max(MIN_RETRY_DELAY_MS, delayMs);
        MessagePostProcessor withExpiration = rabbitMessage -> {
            rabbitMessage.getMessageProperties().setExpiration(String.valueOf(expirationMs));
            return rabbitMessage;
        };
        rabbitTemplate.convertAndSend(PushMqConfig.RETRY_EXCHANGE, PushMqConfig.RETRY_ROUTING_KEY,
                message, withExpiration);
    }

    private void sendToDispatchQueue(PushDispatchMessage message) {
        rabbitTemplate.convertAndSend(PushMqConfig.DISPATCH_EXCHANGE, PushMqConfig.DISPATCH_ROUTING_KEY, message);
    }

    /** 去掉列表中的 null 元素，返回新列表。 */
    private List<Long> removeNulls(List<Long> ids) {
        List<Long> result = new ArrayList<>(ids.size());
        for (Long id : ids) {
            if (id != null) {
                result.add(id);
            }
        }
        return result;
    }
}
