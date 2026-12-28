package com.saas.user.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.api.dto.stat.MemberSimpleDTO;
import com.saas.api.dto.stat.MemberStatDTO;
import com.saas.api.dto.tenant.CreateTenantDTO;
import com.saas.api.dto.user.MemberOptionDTO;
import com.saas.api.dto.user.MemberTenantDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.user.domain.dto.JoinDTO;
import com.saas.user.domain.dto.MemberImportDTO;
import com.saas.user.domain.dto.MemberUpdateDTO;
import com.saas.user.domain.dto.ResetPasswordDTO;
import com.saas.user.domain.po.Member;
import com.saas.user.domain.vo.MemberImportResultVO;
import com.saas.user.domain.vo.MemberVO;

import java.util.List;

/**
 * 企业成员业务接口。
 */
public interface IMemberService extends IService<Member> {

    MemberVO join(JoinDTO dto);

    /** 指定用户凭邀请码加入企业，供员工注册流程复用。 */
    MemberVO joinForUser(Long userId, String inviteCode);

    MemberVO createEnterprise(CreateTenantDTO dto);

    PageDTO<MemberVO> pageMembers(PageQuery query);

    MemberImportResultVO importMembers(MemberImportDTO dto);

    boolean resetPassword(Long id, ResetPasswordDTO dto);

    List<Long> employeeIds(Long tenantId, Long departmentId);

    MemberStatDTO stats(Long tenantId);

    MemberSimpleDTO getMember(Long tenantId, Long userId);

    boolean updateMember(Long id, MemberUpdateDTO dto);

    boolean removeMember(Long id);

    List<MemberTenantDTO> myTenants(Long userId);

    /** 推送选人选项：用户名、手机号与部门。 */
    List<MemberOptionDTO> memberOptions(Long tenantId);
}
