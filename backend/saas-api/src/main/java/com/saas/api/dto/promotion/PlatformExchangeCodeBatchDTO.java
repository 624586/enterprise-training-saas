package com.saas.api.dto.promotion;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 平台管理员批量生成企业兑换码的参数。
 */
@Data
public class PlatformExchangeCodeBatchDTO {
    private Integer count;
    private Long targetId;
    private LocalDateTime expireTime;
}
