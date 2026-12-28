package com.saas.api.dto.tenant;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 邀请码信息（服务间调用）。
 */
@Data
public class InviteCodeDTO {
    private Long id;
    private Long tenantId;
    private String code;
    private Long departmentId;
    private Long roleId;
    private Integer maxTimes;
    private Integer usedTimes;
    private LocalDateTime expireTime;
    private Integer status;
}
