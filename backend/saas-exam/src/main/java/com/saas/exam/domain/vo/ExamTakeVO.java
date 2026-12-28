package com.saas.exam.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * 考试信息与题目（不包含答案）。
 */
@Data
@ApiModel(description = "考试")
public class ExamTakeVO {
    private Long id;
    private String name;
    private Integer type;
    private Integer totalScore;
    private Integer duration;
    private List<Long> questionIds;
    private List<QuestionTakeVO> questions;
}
