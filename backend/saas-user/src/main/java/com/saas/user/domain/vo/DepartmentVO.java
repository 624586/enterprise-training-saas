package com.saas.user.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 部门视图。
 */
@Data
@ApiModel("部门")
public class DepartmentVO {
    private Long id;
    private Long parentId;
    private String name;
    private Integer sort;
    private List<DepartmentVO> children = new ArrayList<>();
}