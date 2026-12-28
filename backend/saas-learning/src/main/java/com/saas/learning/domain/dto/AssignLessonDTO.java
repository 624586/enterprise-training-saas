package com.saas.learning.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 指派学习参数（可由推送服务调用）。
 */
@Data
@ApiModel(description = "指派学习")
public class AssignLessonDTO {

    @ApiModelProperty("企业 id（为空则取当前上下文）")
    private Long tenantId;

    @ApiModelProperty("员工 id")
    private Long employeeId;

    @ApiModelProperty("课程 id")
    private Long courseId;

    @ApiModelProperty("推送任务 id")
    private Long pushTaskId;

    @ApiModelProperty("完成期限")
    private LocalDateTime deadline;
}
