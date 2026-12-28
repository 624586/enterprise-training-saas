package com.saas.api.dto.platform;

/**
 * 平台级角色常量。
 */
public final class PlatformRole {
    public static final String NONE = "NONE";
    public static final String PLATFORM_OPS = "PLATFORM_OPS";
    public static final String PLATFORM_ADMIN = "PLATFORM_ADMIN";

    private PlatformRole() {
    }

    public static boolean isValid(String role) {
        return NONE.equals(role) || PLATFORM_OPS.equals(role) || PLATFORM_ADMIN.equals(role);
    }
}
