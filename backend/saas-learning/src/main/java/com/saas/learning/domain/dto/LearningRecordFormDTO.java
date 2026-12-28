package com.saas.learning.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 上报学习记录参数。
 */
@Data
@ApiModel(description = "学习记录上报")
public class LearningRecordFormDTO {

    @ApiModelProperty("课表 id")
    @NotNull(message = "课表id不能为空")
    private Long lessonId;

    @ApiModelProperty("小节 id")
    @NotNull(message = "小节id不能为空")
    private Long sectionId;

    @ApiModelProperty("已观看秒数")
    private Integer moment = 0;

    @ApiModelProperty("小节总时长")
    private Integer duration = 0;

    @ApiModelProperty("是否完成")
    private Boolean finished = false;
}
