package com.saas.api.dto.auth;

import lombok.Data;

/**
 * 权限信息。
 */
@Data
public class PermissionDTO {
    private Long id;
    private Long parentId;
    private String name;
    private Integer type;
    private String path;
    private String method;
    private Integer sort;
}