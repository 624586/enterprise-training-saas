package com.saas.api.dto.tenant;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 自助创建企业参数。
 */
@Data
public class CreateTenantDTO {
    private String name;
    private String code;
    private String logo;
    private String domain;
    private String contactName;
    private String contactPhone;
    private LocalDateTime expireTime;
}