package com.saas.auth.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.util.List;

/**
 * 角色视图。
 */
@Data
@ApiModel("角色")
public class RoleVO {
    private Long id;
    private String name;
    private String code;
    private String description;
    private List<Long> permissionIds;
}