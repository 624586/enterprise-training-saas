package com.saas.course.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 课程列表项。
 */
@Data
@ApiModel(description = "课程信息")
public class CourseVO {

    @ApiModelProperty("课程 id")
    private Long id;

    @ApiModelProperty("名称")
    private String name;

    @ApiModelProperty("封面")
    private String coverUrl;

    @ApiModelProperty("简介")
    private String intro;

    @ApiModelProperty("状态：0草稿 1待审核 2已上架 3已下架")
    private Integer status;

    @ApiModelProperty("发布时间")
    private LocalDateTime publishTime;

    @ApiModelProperty("创建时间")
    private LocalDateTime createTime;
}
