package com.saas.exam.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * 单题批阅结果。
 */
@Data
@ApiModel(description = "批阅结果")
public class ExamResultVO {
    private Long questionId;
    private String name;
    private Integer type;
    private List<String> options;
    private String userAnswer;
    private String correctAnswer;
    private String analysis;
    private Boolean correct;
    private Integer score;
}
