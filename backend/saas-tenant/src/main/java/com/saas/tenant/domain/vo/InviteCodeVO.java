package com.saas.tenant.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 邀请码信息返回结果。
 */
@Data
@ApiModel(description = "邀请码信息")
public class InviteCodeVO {

    @ApiModelProperty("邀请码 id")
    private Long id;

    @ApiModelProperty("所属企业 id")
    private Long tenantId;

    @ApiModelProperty("邀请码")
    private String code;

    @ApiModelProperty("默认部门 id")
    private Long departmentId;

    @ApiModelProperty("默认角色 id")
    private Long roleId;

    @ApiModelProperty("最大使用次数，0 不限")
    private Integer maxTimes;

    @ApiModelProperty("已使用次数")
    private Integer usedTimes;

    @ApiModelProperty("过期时间")
    private LocalDateTime expireTime;

    @ApiModelProperty("状态：1启用 0停用")
    private Integer status;
}
