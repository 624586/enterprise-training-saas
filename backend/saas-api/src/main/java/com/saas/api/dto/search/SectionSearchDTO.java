package com.saas.api.dto.search;

import lombok.Data;

/**
 * 小节搜索文档。
 */
@Data
public class SectionSearchDTO {
    private Long sectionId;
    private String name;
    private Integer type;
    private Integer duration;
}