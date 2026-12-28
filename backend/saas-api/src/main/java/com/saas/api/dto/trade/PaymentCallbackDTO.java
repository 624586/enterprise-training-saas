package com.saas.api.dto.trade;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 支付成功回调参数。
 */
@Data
public class PaymentCallbackDTO {
    private Long orderId;
    private BigDecimal amount;
    private String tradeNo;
    private String channel;
}