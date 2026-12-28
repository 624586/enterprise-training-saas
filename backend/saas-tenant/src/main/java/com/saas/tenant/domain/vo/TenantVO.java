package com.saas.tenant.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 企业信息返回结果。
 */
@Data
@ApiModel(description = "企业信息")
public class TenantVO {

    @ApiModelProperty("企业 id")
    private Long id;

    @ApiModelProperty("企业名称")
    private String name;

    @ApiModelProperty("企业编码")
    private String code;

    @ApiModelProperty("企业 LOGO")
    private String logo;

    @ApiModelProperty("绑定域名")
    private String domain;

    @ApiModelProperty("联系人")
    private String contactName;

    @ApiModelProperty("联系电话")
    private String contactPhone;

    @ApiModelProperty("状态：0试用 1正常 2欠费 3停用")
    private Integer status;

    @ApiModelProperty("到期时间")
    private LocalDateTime expireTime;

    @ApiModelProperty("创建时间")
    private LocalDateTime createTime;
}
