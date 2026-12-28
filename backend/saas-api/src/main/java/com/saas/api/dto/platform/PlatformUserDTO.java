package com.saas.api.dto.platform;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 平台账号信息。
 */
@Data
public class PlatformUserDTO {
    private Long id;
    private String phone;
    private String name;
    private Integer status;
    private String platformRole;
    private LocalDateTime createTime;
}
