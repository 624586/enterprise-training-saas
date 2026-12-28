package com.saas.search.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

/**
 * 搜索结果。
 */
@Data
@ApiModel("搜索结果")
public class SearchResultVO {
    private String type;
    private Long courseId;
    private Long sectionId;
    private String title;
    private String highlight;
    private String coverUrl;
    private Integer score;
}