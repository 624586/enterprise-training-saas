package com.saas.api.dto.stat;

import lombok.Data;

/**
 * 部门成员统计。
 */
@Data
public class DepartmentMemberStatDTO {
    private Long departmentId;
    private String departmentName;
    private Long memberCount;
}