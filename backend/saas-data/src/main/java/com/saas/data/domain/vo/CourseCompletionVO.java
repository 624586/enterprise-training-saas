package com.saas.data.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

/**
 * 课程完课统计。
 */
@Data
@ApiModel("课程完课统计")
public class CourseCompletionVO {
    private Long courseId;
    private String courseName;
    private Long assignedCount;
    private Long completedCount;
    private Double completionRate;
}