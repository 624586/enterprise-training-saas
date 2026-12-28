package com.saas.api.dto.tenant;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 企业简要信息。
 */
@Data
public class TenantSimpleDTO {
    private Long id;
    private String name;
    private String code;
    private String logo;
    private String contactName;
    private String contactPhone;
    private Integer status;
    private LocalDateTime expireTime;
    private LocalDateTime createTime;
}
