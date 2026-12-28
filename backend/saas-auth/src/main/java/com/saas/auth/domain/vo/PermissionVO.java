package com.saas.auth.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 权限视图。
 */
@Data
@ApiModel("权限")
public class PermissionVO {
    private Long id;
    private Long parentId;
    private String name;
    private Integer type;
    private String path;
    private String method;
    private Integer sort;
    private List<PermissionVO> children = new ArrayList<>();
}