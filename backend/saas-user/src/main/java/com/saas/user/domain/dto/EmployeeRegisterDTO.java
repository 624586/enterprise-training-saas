package com.saas.user.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;

/**
 * 员工注册参数：创建全局账号并直接凭邀请码加入企业。
 */
@Data
@ApiModel(description = "员工注册")
public class EmployeeRegisterDTO {

    @ApiModelProperty("姓名")
    @NotBlank(message = "请输入姓名")
    private String name;

    @ApiModelProperty("手机号")
    @NotBlank(message = "请输入手机号")
    @Pattern(regexp = "^1\\d{10}$", message = "请输入 11 位手机号")
    private String phone;

    @ApiModelProperty("密码")
    @NotBlank(message = "请输入密码")
    private String password;

    @ApiModelProperty("企业邀请码")
    @NotBlank(message = "请输入企业邀请码")
    private String inviteCode;
}