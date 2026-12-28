package com.saas.user.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;

/**
 * 企业管理员注册并提交入驻申请。
 * <p>账号信息与公司信息一次提交，审核通过前不会创建企业。</p>
 */
@Data
@ApiModel(description = "企业入驻申请")
public class EnterpriseApplyDTO {

    @ApiModelProperty("管理员姓名")
    @NotBlank(message = "请输入姓名")
    private String name;

    @ApiModelProperty("登录手机号")
    @NotBlank(message = "请输入手机号")
    @Pattern(regexp = "^1\\d{10}$", message = "请输入 11 位手机号")
    private String phone;

    @ApiModelProperty("登录密码")
    @NotBlank(message = "请输入密码")
    private String password;

    @ApiModelProperty("企业名称")
    @NotBlank(message = "请输入企业名称")
    private String companyName;

    @ApiModelProperty("企业编码")
    @NotBlank(message = "请输入企业编码")
    private String companyCode;

    @ApiModelProperty("联系人姓名")
    @NotBlank(message = "请输入联系人姓名")
    private String contactName;

    @ApiModelProperty("联系电话")
    @NotBlank(message = "请输入联系电话")
    private String contactPhone;

    @ApiModelProperty("所属行业")
    @NotBlank(message = "请选择所属行业")
    private String industry;

    @ApiModelProperty("企业规模")
    @NotBlank(message = "请选择企业规模")
    private String employeeScale;

    @ApiModelProperty("所在城市")
    @NotBlank(message = "请输入所在城市")
    private String city;

    @ApiModelProperty("详细地址")
    @NotBlank(message = "请输入详细地址")
    private String address;

    @ApiModelProperty("统一社会信用代码")
    private String socialCreditCode;

    @ApiModelProperty("申请备注")
    private String remark;
}