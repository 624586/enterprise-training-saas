package com.saas.api.dto.auth;

import lombok.Data;

import java.util.List;

/**
 * 登录后的用户身份、角色和企业上下文。
 */
@Data
public class UserAccessContextDTO {
    private Long userId;
    private String name;
    private String defaultRealm;
    private Long defaultTenantId;
    private String platformRole;
    private List<RoleDTO> roles;
    private List<TenantAccessDTO> tenants;
}
