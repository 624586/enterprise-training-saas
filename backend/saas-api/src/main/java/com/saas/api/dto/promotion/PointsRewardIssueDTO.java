package com.saas.api.dto.promotion;

import lombok.Data;

/**
 * 企业累计积分奖励券发放参数。
 */
@Data
public class PointsRewardIssueDTO {
    private Long tenantId;
    private Long totalPoints;
}
