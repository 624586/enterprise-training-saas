package com.saas.api.dto.promotion;

import lombok.Data;

/**
 * 优惠券释放参数。
 */
@Data
public class CouponReleaseDTO {
    private Long tenantId;
    private Long userId;
    private Long userCouponId;
}