package com.saas.user.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 重置成员登录密码。
 */
@Data
@ApiModel(description = "重置密码")
public class ResetPasswordDTO {
    @NotBlank(message = "新密码不能为空")
    @ApiModelProperty("新密码")
    private String password;
}
