package com.saas.user.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 用户信息。
 */
@Data
@ApiModel(description = "用户信息")
public class UserVO {
    private Long id;
    private String phone;
    private String name;
    private String icon;
    private Integer status;
    private String platformRole;
}
