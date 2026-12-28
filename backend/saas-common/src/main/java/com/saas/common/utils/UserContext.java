package com.saas.common.utils;

/**
 * 当前登录用户上下文，保存在线程本地变量中。
 * <p>请求进入时由 TenantUserInterceptor 从网关注入的 user-info 请求头写入，请求结束后清理。</p>
 */
public class UserContext {

    private static final ThreadLocal<Long> USER_HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void setUser(Long userId) {
        USER_HOLDER.set(userId);
    }

    public static Long getUser() {
        return USER_HOLDER.get();
    }

    public static void removeUser() {
        USER_HOLDER.remove();
    }
}
