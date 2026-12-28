package com.saas.api.dto.course;

import lombok.Data;

/**
 * 课程简版信息（服务间调用）。
 */
@Data
public class CourseSimpleDTO {
    private Long id;
    private String name;
    private String coverUrl;
    private Integer status;
}
