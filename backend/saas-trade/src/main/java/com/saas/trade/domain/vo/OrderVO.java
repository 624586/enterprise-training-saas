package com.saas.trade.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单视图。
 */
@Data
@ApiModel("订单")
public class OrderVO {
    private Long id;
    private Long planId;
    private Integer seats;
    private Integer months;
    private BigDecimal totalAmount;
    private BigDecimal discountAmount;
    private BigDecimal realAmount;
    private Integer status;
    private LocalDateTime payTime;
    private LocalDateTime createTime;
    private List<OrderDetailVO> details;
}