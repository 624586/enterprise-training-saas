package com.saas.tenant.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.saas.tenant.domain.po.Tenant;
import com.saas.tenant.mapper.SubscriptionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 租户到期处理任务。
 * <p>到期企业标记为欠费，到期的生效订阅标记为到期。调度入口由本地定时器或 XXL-Job 适配器调用。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TenantExpiryJob {

    /** 企业状态：0试用 1正常 2欠费 */
    private static final int TENANT_STATUS_TRIAL = 0;
    private static final int TENANT_STATUS_NORMAL = 1;
    private static final int TENANT_STATUS_OVERDUE = 2;

    /** 订阅状态：1生效 2到期 */
    private static final int SUBSCRIPTION_STATUS_ACTIVE = 1;
    private static final int SUBSCRIPTION_STATUS_EXPIRED = 2;

    private final ITenantService tenantService;
    private final SubscriptionMapper subscriptionMapper;

    @Value("${saas.tenant.expiry-time-zone:Asia/Shanghai}")
    private String expiryTimeZone;

    @Transactional
    public void expireTenants() {
        LocalDateTime now = LocalDateTime.now(ZoneId.of(expiryTimeZone));

        // 试用或正常状态、且已过期的企业，转为欠费
        int expiredTenants = tenantService.getBaseMapper().update(null, new LambdaUpdateWrapper<Tenant>()
                .lt(Tenant::getExpireTime, now)
                .in(Tenant::getStatus, TENANT_STATUS_TRIAL, TENANT_STATUS_NORMAL)
                .set(Tenant::getStatus, TENANT_STATUS_OVERDUE));

        // 结束时间已到的生效订阅，转为到期
        int expiredSubscriptions = subscriptionMapper.expireOverdueSubscriptions(
                now, SUBSCRIPTION_STATUS_ACTIVE, SUBSCRIPTION_STATUS_EXPIRED);

        log.info("租户到期处理完成, tenants={}, subscriptions={}", expiredTenants, expiredSubscriptions);
    }
}
