package com.saas.message.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 学习/考试提醒参数。
 */
@Data
@ApiModel("学习考试提醒参数")
public class RemindDTO {

    @ApiModelProperty(value = "提醒类型：2学习提醒 3考试提醒", required = true)
    @NotNull(message = "提醒类型不能为空")
    private Integer type;

    @ApiModelProperty("目标类型：1全员 2部门 3名单")
    private Integer targetType = 1;

    @ApiModelProperty("部门 id（targetType=2 时使用）")
    private Long departmentId;

    @ApiModelProperty("员工 id 列表（targetType=3 时使用）")
    private List<Long> employeeIds;

    @ApiModelProperty("提醒标题，不传使用默认标题")
    private String title;

    @ApiModelProperty("提醒内容，不传使用默认内容")
    private String content;
}