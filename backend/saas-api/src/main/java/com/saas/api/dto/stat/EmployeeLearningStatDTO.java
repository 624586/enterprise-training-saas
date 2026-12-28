package com.saas.api.dto.stat;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 按员工统计学习情况。
 */
@Data
public class EmployeeLearningStatDTO {
    private Long employeeId;
    private Long assignedCount;
    private Long completedCount;
    private Long inProgressCount;
    private Double completionRate;
    private LocalDateTime lastLearnTime;
}