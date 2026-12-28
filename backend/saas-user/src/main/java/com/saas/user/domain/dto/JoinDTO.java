package com.saas.user.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 用邀请码加入企业参数。
 */
@Data
@ApiModel(description = "加入企业")
public class JoinDTO {

    @ApiModelProperty("企业邀请码")
    @NotBlank(message = "邀请码不能为空")
    private String inviteCode;
}
