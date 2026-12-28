package com.saas.push.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 创建推送任务参数。
 */
@Data
@ApiModel(description = "推送任务")
public class PushFormDTO {

    @ApiModelProperty("标题")
    private String title;

    @ApiModelProperty("课程 id")
    @NotNull(message = "课程id不能为空")
    private Long courseId;

    @ApiModelProperty("目标类型：1全员 2部门 3名单")
    private Integer targetType = 1;

    @ApiModelProperty("部门 id 列表（targetType=2 时使用，支持多选）")
    private List<Long> departmentIds;

    @ApiModelProperty("员工 id 列表（targetType=3 时使用）")
    private List<Long> employeeIds;

    @ApiModelProperty("完成期限")
    private LocalDateTime deadline;

    @ApiModelProperty("是否必学")
    private Boolean required = true;
}
