package com.saas.data.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

/**
 * 部门学习统计。
 */
@Data
@ApiModel("部门学习统计")
public class DepartmentCompletionVO {
    private Long departmentId;
    private String departmentName;
    private Long totalMembers;
    private Long activeMembers;
    private Long assignedCount;
    private Long completedCount;
    private Double completionRate;
}