package com.saas.api.dto.auth;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 当前用户可访问的企业与角色。
 */
@Data
public class TenantAccessDTO {
    private Long tenantId;
    private String tenantName;
    private String tenantCode;
    private String tenantLogo;
    private Integer tenantStatus;
    private LocalDateTime expireTime;
    private Long roleId;
    private String roleCode;
    private String roleName;
    /** admin 或 employee */
    private String realm;
}