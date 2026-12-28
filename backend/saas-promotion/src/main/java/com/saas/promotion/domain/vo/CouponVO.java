package com.saas.promotion.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券视图。
 */
@Data
@ApiModel("优惠券")
public class CouponVO {
    private Long id;
    private String name;
    private Integer type;
    private BigDecimal discount;
    private BigDecimal threshold;
    private Integer totalNum;
    private Integer issuedNum;
    private Integer perLimit;
    private LocalDateTime beginTime;
    private LocalDateTime endTime;
    private Integer status;
}