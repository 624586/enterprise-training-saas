package com.saas.exam.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 创建题目参数。
 */
@Data
@ApiModel(description = "题目表单")
public class QuestionFormDTO {

    @ApiModelProperty("题干")
    @NotBlank(message = "题干不能为空")
    private String name;

    @ApiModelProperty("类型：1单选 2多选 3不定项 4判断 5主观")
    @NotNull(message = "题型不能为空")
    private Integer type;

    @ApiModelProperty("难易度：1简单 2中等 3困难")
    private Integer difficulty = 1;

    @ApiModelProperty("分值")
    private Integer score = 5;

    @ApiModelProperty("选项（选择题）")
    private List<String> options;

    @ApiModelProperty("正确答案")
    private String answer;

    @ApiModelProperty("解析")
    private String analysis;
}
