package com.saas.api.dto.plan;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订阅激活并生成账单参数。
 */
@Data
public class ActivateAndBillDTO {
    private Long tenantId;
    private Long planId;
    private Integer seats;
    private Integer months;
    private Long orderId;
    private BigDecimal totalAmount;
    private BigDecimal discountAmount;
    private BigDecimal realAmount;
    private LocalDateTime payTime;
    /** 0购买/续费，1当前订阅增加席位。 */
    private Integer changeType;
    private Long subscriptionId;
    private Integer previousSeats;
}
