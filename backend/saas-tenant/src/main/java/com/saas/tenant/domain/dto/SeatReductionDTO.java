package com.saas.tenant.domain.dto;

import lombok.Data;

/** 安排订阅到期后生效的席位数。 */
@Data
public class SeatReductionDTO {
    private Integer seats;
}
