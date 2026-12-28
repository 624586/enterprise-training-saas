package com.saas.tenant.service;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * XXL-Job 关闭时使用的本地单机定时入口。
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "saas.job", name = "enabled", havingValue = "false", matchIfMissing = true)
public class TenantExpiryScheduler {

    private final TenantExpiryJob tenantExpiryJob;

    @Scheduled(cron = "${saas.tenant.expiry-cron:0 10 1 * * ?}",
            zone = "${saas.tenant.expiry-time-zone:Asia/Shanghai}")
    public void expireTenants() {
        tenantExpiryJob.expireTenants();
    }
}
