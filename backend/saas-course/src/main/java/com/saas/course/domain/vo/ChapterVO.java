package com.saas.course.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * 章节信息（含小节）。
 */
@Data
@ApiModel(description = "章节信息")
public class ChapterVO {

    @ApiModelProperty("章节 id")
    private Long id;

    @ApiModelProperty("名称")
    private String name;

    @ApiModelProperty("排序")
    private Integer sort;

    @ApiModelProperty("小节列表")
    private List<SectionVO> sections;
}
