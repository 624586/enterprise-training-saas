package com.saas.data.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.util.List;

/**
 * 完课率与活跃度报表。
 */
@Data
@ApiModel("完课率与活跃度报表")
public class CompletionReportVO {
    private Long totalAssignments;
    private Long completedAssignments;
    private Long inProgressAssignments;
    private Long overdueAssignments;
    private Double completionRate;
    private List<CourseCompletionVO> byCourse;
    private List<DepartmentCompletionVO> byDepartment;
}