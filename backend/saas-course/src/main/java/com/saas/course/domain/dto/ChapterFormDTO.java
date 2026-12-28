package com.saas.course.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 章节表单。
 */
@Data
@ApiModel(description = "章节表单")
public class ChapterFormDTO {

    @ApiModelProperty("课程 id")
    @NotNull(message = "课程id不能为空")
    private Long courseId;

    @ApiModelProperty("章节名称")
    @NotBlank(message = "章节名称不能为空")
    private String name;

    @ApiModelProperty("排序")
    private Integer sort;
}
