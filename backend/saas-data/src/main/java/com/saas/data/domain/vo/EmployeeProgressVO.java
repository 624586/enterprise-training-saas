package com.saas.data.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 员工学习进度。
 */
@Data
@ApiModel("员工学习进度")
public class EmployeeProgressVO {
    private Long userId;
    private String name;
    private Long departmentId;
    private String departmentName;
    private Long assignedCount;
    private Long completedCount;
    private Long inProgressCount;
    private Double completionRate;
    private LocalDateTime lastLearnTime;
}