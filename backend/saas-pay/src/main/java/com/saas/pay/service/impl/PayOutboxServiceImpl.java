package com.saas.pay.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.saas.common.exception.BizException;
import com.saas.api.dto.trade.PaymentCallbackDTO;
import com.saas.api.dto.trade.RefundCallbackDTO;
import com.saas.pay.domain.po.PayOutboxMessage;
import com.saas.pay.mapper.PayOutboxMapper;
import com.saas.pay.mapper.RefundMapper;
import com.saas.pay.service.IPayOutboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 支付与退款回调 Outbox 实现。
 */
@Service
@RequiredArgsConstructor
public class PayOutboxServiceImpl extends ServiceImpl<PayOutboxMapper, PayOutboxMessage>
        implements IPayOutboxService {

    private static final long LOCK_SECONDS = 120L;
    private static final long INITIAL_RETRY_SECONDS = 5L;
    private static final long MAX_RETRY_SECONDS = 1800L;
    private static final int MAX_ERROR_LENGTH = 1000;
    private static final int REFUND_APPROVED = 1;
    private static final int REFUND_COMPLETE = 3;

    private final ObjectMapper objectMapper;
    private final RefundMapper refundMapper;

    /**
     * 与支付状态变更处于同一事务，防止状态成功但未留下回调记录。
     */
    @Override
    @Transactional
    public Long enqueuePayment(Long tenantId, Long payRecordId, PaymentCallbackDTO callback) {
        return enqueue(tenantId, PayOutboxMessage.TYPE_PAYMENT_SUCCESS, payRecordId, callback);
    }

    /**
     * 与退款审核状态变更处于同一事务。
     */
    @Override
    @Transactional
    public Long enqueueRefund(Long tenantId, Long refundId, RefundCallbackDTO callback) {
        return enqueue(tenantId, PayOutboxMessage.TYPE_REFUND_APPROVED, refundId, callback);
    }

    private Long enqueue(Long tenantId, String eventType, Long aggregateId, Object callback) {
        PayOutboxMessage message = new PayOutboxMessage()
                .setTenantId(tenantId)
                .setEventType(eventType)
                .setAggregateId(aggregateId)
                .setPayload(serialize(callback))
                .setStatus(PayOutboxMessage.STATUS_PENDING)
                .setAttempts(0)
                .setNextRetryTime(LocalDateTime.now())
                .setDeleted(0);
        if (baseMapper.insert(message) != 1) {
            throw new BizException("支付回调消息写入失败");
        }
        return message.getId();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public PayOutboxMessage claimById(Long messageId) {
        LocalDateTime now = LocalDateTime.now();
        PayOutboxMessage message = baseMapper.lockClaimableById(messageId, now);
        return claim(message, now);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public PayOutboxMessage claimNextDue() {
        LocalDateTime now = LocalDateTime.now();
        PayOutboxMessage message = baseMapper.lockNextClaimable(now);
        return claim(message, now);
    }

    private PayOutboxMessage claim(PayOutboxMessage message, LocalDateTime now) {
        if (message == null) {
            return null;
        }
        LocalDateTime lockedUntil = now.plusSeconds(LOCK_SECONDS);
        if (baseMapper.markProcessing(message.getId(), now, lockedUntil) != 1) {
            return null;
        }
        int attempts = message.getAttempts() == null ? 0 : message.getAttempts();
        return message.setStatus(PayOutboxMessage.STATUS_PROCESSING)
                .setAttempts(attempts + 1)
                .setLockedUntil(lockedUntil);
    }

    /**
     * 完成退款和 Outbox 状态更新共用一个数据库事务。
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean complete(PayOutboxMessage message) {
        if (message == null || message.getId() == null || message.getAttempts() == null) {
            return false;
        }
        PayOutboxMessage current = baseMapper.lockById(message.getId());
        if (!isCurrentClaim(current, message)) {
            return false;
        }

        if (PayOutboxMessage.TYPE_REFUND_APPROVED.equals(current.getEventType())) {
            completeRefund(current);
        } else if (!PayOutboxMessage.TYPE_PAYMENT_SUCCESS.equals(current.getEventType())) {
            throw new BizException("未知的支付回调消息类型");
        }

        LocalDateTime now = LocalDateTime.now();
        if (baseMapper.markCompleted(current.getId(), current.getAttempts(), now) != 1) {
            throw new BizException("支付回调消息完成状态更新失败");
        }
        return true;
    }

    private void completeRefund(PayOutboxMessage message) {
        Integer refundStatus = refundMapper.selectStatusForOutbox(message.getAggregateId(), message.getTenantId());
        if (Objects.equals(refundStatus, REFUND_APPROVED)) {
            LocalDateTime now = LocalDateTime.now();
            int changed = refundMapper.completeApprovedRefund(message.getAggregateId(), message.getTenantId(), now);
            if (changed > 0) {
                return;
            }
            refundStatus = refundMapper.selectStatusForOutbox(message.getAggregateId(), message.getTenantId());
        }
        if (!Objects.equals(refundStatus, REFUND_COMPLETE)) {
            throw new BizException("退款状态与回调消息不一致");
        }
    }

    private boolean isCurrentClaim(PayOutboxMessage current, PayOutboxMessage claimed) {
        return current != null
                && Objects.equals(current.getStatus(), PayOutboxMessage.STATUS_PROCESSING)
                && Objects.equals(current.getAttempts(), claimed.getAttempts());
    }

    /**
     * 暂存错误并安排指数退避重试；延迟在 5 秒到 30 分钟之间。
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markRetry(PayOutboxMessage message, String error) {
        if (message == null || message.getId() == null || message.getAttempts() == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        int exponent = Math.min(Math.max(message.getAttempts() - 1, 0), 20);
        long delay = Math.min(MAX_RETRY_SECONDS, INITIAL_RETRY_SECONDS * (1L << exponent));
        String lastError = normalizeError(error);
        baseMapper.markRetry(
                message.getId(),
                message.getAttempts(),
                now.plusSeconds(delay),
                lastError,
                now);
    }

    private String serialize(Object callback) {
        try {
            return objectMapper.writeValueAsString(callback);
        } catch (JsonProcessingException e) {
            throw new BizException("支付回调参数序列化失败");
        }
    }

    private String normalizeError(String error) {
        if (error == null || error.trim().isEmpty()) {
            return "未知回调错误";
        }
        String normalized = error.replace('\r', ' ').replace('\n', ' ').trim();
        return normalized.length() > MAX_ERROR_LENGTH
                ? normalized.substring(0, MAX_ERROR_LENGTH)
                : normalized;
    }
}
