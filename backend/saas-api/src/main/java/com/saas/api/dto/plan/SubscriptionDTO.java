package com.saas.api.dto.plan;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订阅信息（服务间调用）。
 */
@Data
public class SubscriptionDTO {
    private Long id;
    private Long tenantId;
    private Long planId;
    private Integer seats;
    private Integer pendingSeats;
    private LocalDateTime pendingSeatsEffectiveAt;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer status;
}
