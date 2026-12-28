package com.saas.api.dto.trade;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 退款完成回调参数。
 */
@Data
public class RefundCallbackDTO {
    private Long orderId;
    private BigDecimal amount;
    private String reason;
}