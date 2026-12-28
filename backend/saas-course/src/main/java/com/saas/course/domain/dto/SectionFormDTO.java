package com.saas.course.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 小节表单。
 */
@Data
@ApiModel(description = "小节表单")
public class SectionFormDTO {

    @ApiModelProperty("课程 id")
    @NotNull(message = "课程id不能为空")
    private Long courseId;

    @ApiModelProperty("章节 id")
    @NotNull(message = "章节id不能为空")
    private Long chapterId;

    @ApiModelProperty("小节名称")
    @NotBlank(message = "小节名称不能为空")
    private String name;

    @ApiModelProperty("类型：1视频 2考试")
    private Integer type = 1;

    @ApiModelProperty("视频地址")
    private String videoUrl;

    @ApiModelProperty("时长（秒）")
    private Integer duration;

    @ApiModelProperty("排序")
    private Integer sort;
}
