package com.saas.api.dto.promotion;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 平台运营端展示的兑换码信息。
 */
@Data
public class PlatformExchangeCodeDTO {
    private Long id;
    private Long tenantId;
    private String code;
    private Long targetId;
    private Integer status;
    private Long usedTenantId;
    private LocalDateTime usedTime;
    private LocalDateTime expireTime;
    private LocalDateTime createTime;
}
