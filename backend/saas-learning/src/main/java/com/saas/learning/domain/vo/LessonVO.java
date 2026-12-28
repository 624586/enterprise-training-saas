package com.saas.learning.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 我的课表项。
 */
@Data
@ApiModel(description = "我的课表")
public class LessonVO {

    @ApiModelProperty("课表 id")
    private Long id;

    @ApiModelProperty("课程 id")
    private Long courseId;

    @ApiModelProperty("课程名称")
    private String courseName;

    @ApiModelProperty("课程封面")
    private String courseCoverUrl;

    @ApiModelProperty("来源：1指派 2推送 3自主")
    private Integer source;

    @ApiModelProperty("状态：0未开始 1学习中 2已完成 3已过期")
    private Integer status;

    @ApiModelProperty("完成期限")
    private LocalDateTime deadline;

    @ApiModelProperty("已学小节数")
    private Integer learnedSections;

    @ApiModelProperty("最近学习小节 id")
    private Long latestSectionId;

    @ApiModelProperty("最近学习时间")
    private LocalDateTime latestLearnTime;
}
