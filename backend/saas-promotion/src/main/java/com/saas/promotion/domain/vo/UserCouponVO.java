package com.saas.promotion.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户优惠券视图。
 */
@Data
@ApiModel("用户优惠券")
public class UserCouponVO {
    private Long id;
    private Long couponId;
    private String name;
    private Integer type;
    private BigDecimal discount;
    private BigDecimal threshold;
    private Integer status;
    private LocalDateTime beginTime;
    private LocalDateTime endTime;
    private LocalDateTime usedTime;
}