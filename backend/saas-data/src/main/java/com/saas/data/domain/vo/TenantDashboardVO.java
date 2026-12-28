package com.saas.data.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.util.List;

/**
 * 企业学习看板。
 */
@Data
@ApiModel("企业学习看板")
public class TenantDashboardVO {
    private Long totalMembers;
    private Long activeMembers;
    private Long totalAssignments;
    private Long completedAssignments;
    private Long inProgressAssignments;
    private Long overdueAssignments;
    private Double completionRate;
    private Long totalLearningDuration;
    private Long examRecords;
    private Long examParticipants;
    private Double examPassRate;
    private Double examAverageScore;
    private Double examCorrectRate;
    private Long totalPoints;
    private List<CourseCompletionVO> courseCompletion;
    private List<DepartmentCompletionVO> departmentCompletion;
}
