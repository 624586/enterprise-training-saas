package com.saas.api.dto.stat;

import lombok.Data;

import java.util.List;

/**
 * 企业成员统计。
 */
@Data
public class MemberStatDTO {
    private Long totalMembers;
    private List<MemberSimpleDTO> members;
    private List<DepartmentMemberStatDTO> departments;
}