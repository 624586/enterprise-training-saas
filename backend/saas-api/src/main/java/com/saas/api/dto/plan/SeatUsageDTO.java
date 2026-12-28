package com.saas.api.dto.plan;

import lombok.Data;

/**
 * 企业席位用量：已购席位、已用席位与剩余可邀请人数。
 */
@Data
public class SeatUsageDTO {
    private Integer seats;
    private Long usedSeats;
    private Long remainingSeats;
    private Integer status;
}
