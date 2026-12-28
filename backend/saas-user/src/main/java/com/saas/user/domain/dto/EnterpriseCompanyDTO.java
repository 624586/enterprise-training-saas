package com.saas.user.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 已登录用户提交企业入驻申请的公司资料。
 * <p>账号已存在，因此这里不再包含姓名、手机号与密码。</p>
 */
@Data
@ApiModel(description = "企业资料")
public class EnterpriseCompanyDTO {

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