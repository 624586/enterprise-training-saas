package com.saas.api.dto.stat;

import lombok.Data;

/**
 * 按课程统计学习情况。
 */
@Data
public class CourseLearningStatDTO {
    private Long courseId;
    private Long assignedCount;
    private Long completedCount;
    private Long inProgressCount;
    private Long overdueCount;
    private Double completionRate;
}