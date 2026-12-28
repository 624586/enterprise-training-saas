package com.saas.pay.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.saas.api.client.TradeClient;
import com.saas.api.dto.trade.PaymentCallbackDTO;
import com.saas.api.dto.trade.RefundCallbackDTO;
import com.saas.common.domain.R;
import com.saas.pay.domain.event.PayOutboxCreatedEvent;
import com.saas.pay.domain.po.PayOutboxMessage;
import com.saas.pay.service.IPayOutboxService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 投递支付与退款回调，并周期性恢复未完成或租约过期的消息。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PayOutboxDispatcher {

    private static final int MAX_MESSAGES_PER_POLL = 20;

    private final IPayOutboxService payOutboxService;
    private final TradeClient tradeClient;
    private final ObjectMapper objectMapper;

    /** 数据库提交后立即尝试一次；失败的消息由定时任务继续重试。 */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMessageCreated(PayOutboxCreatedEvent event) {
        if (event != null && event.getMessageId() != null) {
            dispatchById(event.getMessageId());
        }
    }

    /** 轮询数据库，确保进程重启或投递器故障后仍能恢复消息。 */
    public int dispatchDueMessages() {
        int attempted = 0;
        int failed = 0;
        for (int i = 0; i < MAX_MESSAGES_PER_POLL; i++) {
            PayOutboxMessage message = payOutboxService.claimNextDue();
            if (message == null) {
                break;
            }
            attempted++;
            if (!deliver(message)) {
                failed++;
            }
        }
        if (failed > 0) {
            throw new IllegalStateException("本轮有 " + failed + " 条支付回调消息投递失败，已安排后续重试");
        }
        return attempted;
    }

    private void dispatchById(Long messageId) {
        try {
            PayOutboxMessage message = payOutboxService.claimById(messageId);
            if (message != null) {
                deliver(message);
            }
        } catch (Exception e) {
            log.warn("立即投递支付回调消息失败，消息 ID {}: {}", messageId, safeMessage(e));
        }
    }

    private boolean deliver(PayOutboxMessage message) {
        try {
            if (PayOutboxMessage.TYPE_PAYMENT_SUCCESS.equals(message.getEventType())) {
                PaymentCallbackDTO callback = deserialize(message.getPayload(), PaymentCallbackDTO.class);
                if (callback.getOrderId() == null) {
                    throw new IllegalStateException("支付回调缺少订单 ID");
                }
                requireSuccess(tradeClient.payCallback(callback.getOrderId(), callback));
            } else if (PayOutboxMessage.TYPE_REFUND_APPROVED.equals(message.getEventType())) {
                RefundCallbackDTO callback = deserialize(message.getPayload(), RefundCallbackDTO.class);
                if (callback.getOrderId() == null) {
                    throw new IllegalStateException("退款回调缺少订单 ID");
                }
                requireSuccess(tradeClient.refundCallback(callback.getOrderId(), callback));
            } else {
                throw new IllegalStateException("未知的支付回调消息类型");
            }
            payOutboxService.complete(message);
            return true;
        } catch (Exception e) {
            try {
                payOutboxService.markRetry(message, safeMessage(e));
            } catch (Exception retryError) {
                log.warn("保存支付回调重试状态失败，消息 ID {}: {}", message.getId(), safeMessage(retryError));
            }
            log.warn("支付回调消息投递失败，消息 ID {}，将在退避后重试: {}",
                    message.getId(), safeMessage(e));
            return false;
        }
    }

    private void requireSuccess(R<Boolean> result) {
        if (result == null || result.getCode() != 200 || !Boolean.TRUE.equals(result.getData())) {
            String message = result == null ? "交易服务无响应" : result.getMsg();
            throw new IllegalStateException(message == null || message.trim().isEmpty()
                    ? "交易服务未确认回调"
                    : message);
        }
    }

    private <T> T deserialize(String payload, Class<T> targetType) {
        try {
            return objectMapper.readValue(payload, targetType);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("支付回调消息内容无法读取");
        }
    }

    private String safeMessage(Exception exception) {
        String message = exception.getMessage();
        if (message == null || message.trim().isEmpty()) {
            return exception.getClass().getSimpleName();
        }
        String normalized = message.replace('\r', ' ').replace('\n', ' ').trim();
        return normalized.length() > 500 ? normalized.substring(0, 500) : normalized;
    }
}
