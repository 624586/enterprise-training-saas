package com.saas.tenant.config;

import com.xxl.job.core.executor.impl.XxlJobSpringExecutor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * 仅在明确启用时注册租户服务的 XXL-Job 执行器。
 */
@Configuration
@ConditionalOnProperty(prefix = "saas.job", name = "enabled", havingValue = "true")
public class TenantXxlJobExecutorConfiguration {

    @Bean
    public XxlJobSpringExecutor tenantXxlJobExecutor(
            @Value("${xxl.job.admin.addresses:}") String adminAddresses,
            @Value("${xxl.job.access-token:}") String accessToken,
            @Value("${xxl.job.executor.appname:saas-tenant-executor}") String appName,
            @Value("${xxl.job.executor.address:}") String address,
            @Value("${xxl.job.executor.ip:}") String ip,
            @Value("${xxl.job.executor.port:9997}") int port,
            @Value("${xxl.job.executor.logpath:./logs/xxl-job/tenant}") String logPath,
            @Value("${xxl.job.executor.logretentiondays:30}") int logRetentionDays) {
        if (!StringUtils.hasText(adminAddresses) || !StringUtils.hasText(accessToken)
                || accessToken.trim().length() < 32) {
            throw new IllegalStateException("启用 XXL-Job 时必须配置管理端地址和至少 32 位的访问令牌");
        }
        if (!StringUtils.hasText(address) && !StringUtils.hasText(ip)) {
            throw new IllegalStateException("启用 XXL-Job 时必须配置执行器可被管理端访问的地址或 IP");
        }
        if (port < 1 || port > 65535 || logRetentionDays < 1) {
            throw new IllegalArgumentException("XXL-Job 执行器端口和日志保留天数必须为正数");
        }

        XxlJobSpringExecutor executor = new XxlJobSpringExecutor();
        executor.setAdminAddresses(adminAddresses);
        executor.setAccessToken(accessToken);
        executor.setAppname(appName);
        if (StringUtils.hasText(address)) {
            executor.setAddress(address);
        }
        if (StringUtils.hasText(ip)) {
            executor.setIp(ip);
        }
        executor.setPort(port);
        executor.setLogPath(logPath);
        executor.setLogRetentionDays(logRetentionDays);
        return executor;
    }
}
