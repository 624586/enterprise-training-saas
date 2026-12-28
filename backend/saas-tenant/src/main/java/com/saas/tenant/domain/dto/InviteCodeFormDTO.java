package com.saas.tenant.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 生成邀请码请求参数。
 */
@Data
@ApiModel(description = "邀请码表单")
public class InviteCodeFormDTO {

    @ApiModelProperty("默认部门 id")
    private Long departmentId;

    @ApiModelProperty("默认角色 id")
    private Long roleId;

    @ApiModelProperty("最大使用次数，0 表示不限")
    private Integer maxTimes = 0;

    @ApiModelProperty("过期时间，为空表示长期有效")
    private LocalDateTime expireTime;
}
