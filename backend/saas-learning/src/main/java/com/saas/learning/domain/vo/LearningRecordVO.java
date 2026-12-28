package com.saas.learning.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学习记录项。
 */
@Data
@ApiModel(description = "学习记录")
public class LearningRecordVO {

    @ApiModelProperty("小节 id")
    private Long sectionId;

    @ApiModelProperty("已观看秒数")
    private Integer moment;

    @ApiModelProperty("小节总时长")
    private Integer duration;

    @ApiModelProperty("是否完成")
    private Boolean finished;

    @ApiModelProperty("完成时间")
    private LocalDateTime finishTime;
}
