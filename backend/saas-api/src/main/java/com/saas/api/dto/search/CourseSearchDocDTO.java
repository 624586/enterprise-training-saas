package com.saas.api.dto.search;

import lombok.Data;

import java.util.List;

/**
 * 课程搜索文档。
 */
@Data
public class CourseSearchDocDTO {
    private Long courseId;
    private String courseName;
    private String coverUrl;
    private String intro;
    private List<SectionSearchDTO> sections;
}