package com.saas.exam.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * 答题时的题目（不含答案）。
 */
@Data
@ApiModel(description = "答题题目")
public class QuestionTakeVO {
    private Long id;
    private String name;
    private Integer type;
    private Integer score;
    private List<String> options;
}
