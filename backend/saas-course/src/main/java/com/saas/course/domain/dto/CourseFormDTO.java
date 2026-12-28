package com.saas.course.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 课程表单。
 */
@Data
@ApiModel(description = "课程表单")
public class CourseFormDTO {

    @ApiModelProperty("课程名称")
    @NotBlank(message = "课程名称不能为空")
    private String name;

    @ApiModelProperty("封面")
    private String coverUrl;

    @ApiModelProperty("简介")
    private String intro;
}
