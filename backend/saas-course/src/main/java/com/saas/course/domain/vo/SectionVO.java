package com.saas.course.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 小节信息。
 */
@Data
@ApiModel(description = "小节信息")
public class SectionVO {

    @ApiModelProperty("小节 id")
    private Long id;

    @ApiModelProperty("章节 id")
    private Long chapterId;

    @ApiModelProperty("名称")
    private String name;

    @ApiModelProperty("类型：1视频 2考试")
    private Integer type;

    @ApiModelProperty("视频地址")
    private String videoUrl;

    @ApiModelProperty("时长（秒）")
    private Integer duration;

    @ApiModelProperty("排序")
    private Integer sort;
}
