package com.saas.course.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 课程详情（含章节与小节）。
 */
@Data
@ApiModel(description = "课程详情")
public class CourseDetailVO {

    @ApiModelProperty("课程 id")
    private Long id;

    @ApiModelProperty("名称")
    private String name;

    @ApiModelProperty("封面")
    private String coverUrl;

    @ApiModelProperty("简介")
    private String intro;

    @ApiModelProperty("状态")
    private Integer status;

    @ApiModelProperty("发布时间")
    private LocalDateTime publishTime;

    @ApiModelProperty("章节列表")
    private List<ChapterVO> chapters;
}
