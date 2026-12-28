package com.saas.api.dto.promotion;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 优惠券核销参数。
 */
@Data
public class CouponApplyDTO {
    private Long tenantId;
    private Long userId;
    private Long userCouponId;
    private BigDecimal orderAmount;
}