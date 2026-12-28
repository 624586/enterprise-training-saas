package com.saas.api.dto.auth;

import lombok.Data;

/**
 * 角色信息。
 */
@Data
public class RoleDTO {
    private Long id;
    private Long tenantId;
    private String name;
    private String code;
    private String description;
}