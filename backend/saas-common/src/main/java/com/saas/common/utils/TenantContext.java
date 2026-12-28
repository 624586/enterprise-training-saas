package com.saas.common.utils;

/**
 * 当前企业（租户）上下文，保存在线程本地变量中。
 * <p>请求进入时由 TenantUserInterceptor 从请求头 tenant-id 写入，请求结束后清理。
 * MyBatis-Plus 多租户插件读取这里的值，自动为 SQL 追加 tenant_id 条件。</p>
 * <p>服务间调用或定时任务没有请求头时，需要调用方自行设置并在 finally 中清理。</p>
 */
public class TenantContext {

    private static final ThreadLocal<Long> TENANT_HOLDER = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void setTenant(Long tenantId) {
        TENANT_HOLDER.set(tenantId);
    }

    public static Long getTenant() {
        return TENANT_HOLDER.get();
    }

    public static void removeTenant() {
        TENANT_HOLDER.remove();
    }
}
