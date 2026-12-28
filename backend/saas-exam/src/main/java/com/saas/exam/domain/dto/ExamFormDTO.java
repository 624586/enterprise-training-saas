package com.saas.exam.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import java.util.List;

/**
 * 创建或更新考试参数。
 */
@Data
@ApiModel(description = "考试表单")
public class ExamFormDTO {

    @ApiModelProperty("课程 id")
    private Long courseId;

    @ApiModelProperty("小节 id")
    private Long sectionId;

    @ApiModelProperty("考试名称")
    private String name;

    @ApiModelProperty("类型：1练习 2考试")
    private Integer type = 1;

    @ApiModelProperty("时长（秒），0 不限")
    private Integer duration = 0;

    @ApiModelProperty("题目 id 列表")
    @NotEmpty(message = "题目不能为空")
    private List<Long> questionIds;
}
