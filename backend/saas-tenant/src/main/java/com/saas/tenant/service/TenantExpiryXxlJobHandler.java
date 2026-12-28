package com.saas.tenant.service;

import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * XXL-Job 版租户到期处理入口。
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "saas.job", name = "enabled", havingValue = "true")
public class TenantExpiryXxlJobHandler {

    private final TenantExpiryJob tenantExpiryJob;

    @XxlJob("expireTenants")
    public void expireTenants() {
        tenantExpiryJob.expireTenants();
        XxlJobHelper.log("租户与订阅到期处理完成");
    }
}
