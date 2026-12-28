package com.saas.platform.domain.vo;

import com.saas.api.dto.platform.PlatformStatsDTO;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 平台经营看板。
 */
@Data
public class PlatformDashboardVO {
    private Long totalTenants;
    private Long activeTenants;
    private Long trialTenants;
    private Long disabledTenants;
    private Long expiringSoonTenants;
    private BigDecimal totalRevenue;
    private BigDecimal currentMonthRevenue;
    private Long platformOperatorCount;

    public void apply(PlatformStatsDTO stats) {
        if (stats == null) {
            return;
        }
        this.totalTenants = stats.getTotalTenants();
        this.activeTenants = stats.getActiveTenants();
        this.trialTenants = stats.getTrialTenants();
        this.disabledTenants = stats.getDisabledTenants();
        this.expiringSoonTenants = stats.getExpiringSoonTenants();
        this.totalRevenue = stats.getTotalRevenue();
        this.currentMonthRevenue = stats.getCurrentMonthRevenue();
    }
}
