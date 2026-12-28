package com.saas.api.dto.plan;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 套餐信息（服务间调用）。
 */
@Data
public class PlanDTO {
    private Long id;
    private String name;
    private Integer minSeats;
    private Integer maxSeats;
    private BigDecimal price;
    private Integer months;
    private String features;
    private Integer status;
}