package com.saas.api.dto.user;

import lombok.Data;

/**
 * 用户在企业中的成员上下文。
 */
@Data
public class MemberTenantDTO {
    private Long tenantId;
    private Long roleId;
}