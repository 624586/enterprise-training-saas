package com.saas.auth.domain.dto;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.util.List;

/**
 * 角色权限分配参数。
 */
@Data
@ApiModel("角色权限分配参数")
public class RolePermissionAssignDTO {
    private List<Long> permissionIds;
}