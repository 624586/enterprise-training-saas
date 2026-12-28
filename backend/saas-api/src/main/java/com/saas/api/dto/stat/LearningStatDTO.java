package com.saas.api.dto.stat;

import lombok.Data;

import java.util.List;

/**
 * 企业学习统计。
 */
@Data
public class LearningStatDTO {
    private Long totalAssignments;
    private Long completedAssignments;
    private Long inProgressAssignments;
    private Long overdueAssignments;
    private Long activeLearners;
    private Long totalLearningDuration;
    private List<CourseLearningStatDTO> courses;
    private List<EmployeeLearningStatDTO> employees;
}