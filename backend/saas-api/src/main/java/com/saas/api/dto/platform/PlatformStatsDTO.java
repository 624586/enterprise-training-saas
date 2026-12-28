package com.saas.api.dto.platform;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 平台经营统计数据。
 */
@Data
public class PlatformStatsDTO {
    private Long totalTenants;
    private Long activeTenants;
    private Long trialTenants;
    private Long disabledTenants;
    private Long expiringSoonTenants;
    private BigDecimal totalRevenue;
    private BigDecimal currentMonthRevenue;
}
