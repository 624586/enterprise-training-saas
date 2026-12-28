package com.saas.promotion.domain.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * 批量生成兑换码参数。
 */
@Data
public class ExchangeCodeBatchDTO {
    @NotNull(message = "生成数量不能为空")
    @Min(value = 1, message = "至少生成1个")
    @Max(value = 1000, message = "单次最多生成1000个")
    private Integer count;
    private Long targetId;
    private LocalDateTime expireTime;
}
