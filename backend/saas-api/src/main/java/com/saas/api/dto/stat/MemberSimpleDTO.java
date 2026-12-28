package com.saas.api.dto.stat;

import lombok.Data;

/**
 * 成员简要统计信息。
 */
@Data
public class MemberSimpleDTO {
    private Long userId;
    private String name;
    private Long departmentId;
    private Long roleId;
    private String departmentName;
}