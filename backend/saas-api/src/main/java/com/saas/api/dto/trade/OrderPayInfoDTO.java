package com.saas.api.dto.trade;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 订单支付信息（服务间调用）。
 */
@Data
public class OrderPayInfoDTO {
    private Long orderId;
    private Long tenantId;
    private BigDecimal amount;
    private Integer status;
}