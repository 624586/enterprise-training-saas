package com.saas.tenant.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.time.LocalDateTime;

/**
 * 创建/编辑企业请求参数。
 */
@Data
@ApiModel(description = "企业表单")
public class TenantFormDTO {

    @ApiModelProperty("企业名称")
    @NotBlank(message = "企业名称不能为空")
    private String name;

    @ApiModelProperty("企业编码（唯一）")
    @NotBlank(message = "企业编码不能为空")
    private String code;

    @ApiModelProperty("企业 LOGO")
    private String logo;

    @ApiModelProperty("绑定域名")
    private String domain;

    @ApiModelProperty("联系人")
    private String contactName;

    @ApiModelProperty("联系电话")
    private String contactPhone;

    @ApiModelProperty("到期时间")
    private LocalDateTime expireTime;
}
