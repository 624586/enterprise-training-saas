package com.saas.pay.service;

import com.saas.api.dto.trade.PaymentCallbackDTO;
import com.saas.api.dto.trade.RefundCallbackDTO;
import com.saas.pay.domain.po.PayOutboxMessage;

/**
 * 支付与退款回调 Outbox 服务。
 */
public interface IPayOutboxService {

    Long enqueuePayment(Long tenantId, Long payRecordId, PaymentCallbackDTO callback);

    Long enqueueRefund(Long tenantId, Long refundId, RefundCallbackDTO callback);

    PayOutboxMessage claimById(Long messageId);

    PayOutboxMessage claimNextDue();

    boolean complete(PayOutboxMessage message);

    void markRetry(PayOutboxMessage message, String error);
}
