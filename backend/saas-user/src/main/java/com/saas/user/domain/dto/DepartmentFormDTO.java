package com.saas.user.domain.dto;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 部门表单。
 */
@Data
@ApiModel("部门表单")
public class DepartmentFormDTO {

    private Long parentId = 0L;

    @NotBlank(message = "部门名称不能为空")
    private String name;

    private Integer sort;
}