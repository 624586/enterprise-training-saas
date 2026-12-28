package com.saas.api.dto.user;

import lombok.Data;

/**
 * 推送选人用的成员选项：用户名、手机号与所属部门。
 */
@Data
public class MemberOptionDTO {
    private Long userId;
    private String name;
    private String phone;
    private Long departmentId;
    private String departmentName;
}
