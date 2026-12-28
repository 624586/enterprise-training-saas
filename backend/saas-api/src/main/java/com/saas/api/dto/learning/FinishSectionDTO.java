package com.saas.api.dto.learning;

import lombok.Data;

/**
 * 服务间调用：把指定员工的某个考试小节标记为已完成。
 */
@Data
public class FinishSectionDTO {
    private Long tenantId;
    private Long employeeId;
    private Long courseId;
    private Long sectionId;
    private Integer duration;
}
