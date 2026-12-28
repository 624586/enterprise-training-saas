package com.saas.api.dto.stat;

import lombok.Data;

/**
 * 题目正确率。
 */
@Data
public class QuestionAccuracyDTO {
    private Long questionId;
    private String questionName;
    private Long total;
    private Long correctCount;
    private Double accuracy;
}
