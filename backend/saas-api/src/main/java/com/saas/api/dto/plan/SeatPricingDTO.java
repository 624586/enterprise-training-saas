package com.saas.api.dto.plan;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 按席位计价规则：每人每年的单价，以及允许购买的席位区间。
 */
@Data
public class SeatPricingDTO {
    private BigDecimal unitPricePerYear;
    private Integer minSeats;
    private Integer maxSeats;
}
