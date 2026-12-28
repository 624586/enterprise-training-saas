package com.saas.api.dto.stat;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 考试分数分布。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScoreDistributionDTO {
    private String bucket;
    private Long count;
}