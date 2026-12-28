package com.saas.api.dto.plan;

import lombok.Data;

/**
 * 订阅激活参数。
 */
@Data
public class ActivateSubscriptionDTO {
    private Long tenantId;
    private Long planId;
    private Integer seats;
    private Integer months;
}