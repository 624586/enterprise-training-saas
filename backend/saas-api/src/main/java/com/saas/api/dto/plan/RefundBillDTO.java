package com.saas.api.dto.plan;

import lombok.Data;

/**
 * 订单账单退款参数。
 */
@Data
public class RefundBillDTO {
    private Long tenantId;
    private Long orderId;
    private Integer changeType;
    private Long subscriptionId;
    private Integer previousSeats;
    private Integer targetSeats;
}
