package com.saas.auth.domain.dto;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 权限表单。
 */
@Data
@ApiModel("权限表单")
public class PermissionFormDTO {
    private Long parentId = 0L;

    @NotBlank(message = "权限名称不能为空")
    private String name;

    @NotNull(message = "权限类型不能为空")
    private Integer type;

    private String path;
    private String method;
    private Integer sort = 0;
}