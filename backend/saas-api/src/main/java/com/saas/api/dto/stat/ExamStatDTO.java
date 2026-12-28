package com.saas.api.dto.stat;

import lombok.Data;

import java.util.List;

/**
 * 企业考试统计。
 */
@Data
public class ExamStatDTO {
    private Long totalRecords;
    private Long participantCount;
    private Long passCount;
    private Double passRate;
    private Double averageScore;
    private Double correctRate;
    private List<ScoreDistributionDTO> scoreDistribution;
    private List<QuestionAccuracyDTO> questionAccuracy;
}