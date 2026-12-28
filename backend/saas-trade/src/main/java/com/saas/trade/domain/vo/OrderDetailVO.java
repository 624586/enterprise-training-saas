package com.saas.trade.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 订单明细视图。
 */
@Data
@ApiModel("订单明细")
public class OrderDetailVO {
    private String itemType;
    private Long itemId;
    private String itemName;
    private BigDecimal price;
}