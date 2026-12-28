package com.saas.user.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 成员信息。
 */
@Data
@ApiModel(description = "企业成员")
public class MemberVO {

    @ApiModelProperty("成员 id")
    private Long id;

    @ApiModelProperty("企业 id")
    private Long tenantId;

    @ApiModelProperty("用户 id")
    private Long userId;

    @ApiModelProperty("部门 id")
    private Long departmentId;

    @ApiModelProperty("角色 id")
    private Long roleId;

    @ApiModelProperty("状态")
    private Integer status;

    @ApiModelProperty("加入时间")
    private LocalDateTime joinTime;
}
