package com.saas.api.dto.learning;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 指派学习参数（服务间调用）。
 */
@Data
public class AssignLessonDTO {
    private Long tenantId;
    private Long employeeId;
    private Long courseId;
    private Long pushTaskId;
    private LocalDateTime deadline;
}
