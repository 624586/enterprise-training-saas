package com.saas.api.dto.promotion;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 优惠券核销结果。
 */
@Data
public class CouponApplyResultDTO {
    private Long userCouponId;
    private BigDecimal discountAmount;
    private String description;
}