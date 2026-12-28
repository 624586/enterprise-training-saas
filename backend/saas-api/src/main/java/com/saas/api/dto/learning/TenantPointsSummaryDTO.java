package com.saas.api.dto.learning;

import lombok.Data;

/**
 * 企业学习积分汇总。
 */
@Data
public class TenantPointsSummaryDTO {

    private Long tenantId;
    private Long totalPoints;
}
