package com.saas.user.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.api.dto.user.EnterpriseApplicationVO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.user.domain.dto.EmployeeRegisterDTO;
import com.saas.user.domain.dto.EnterpriseApplyDTO;
import com.saas.user.domain.dto.EnterpriseCompanyDTO;
import com.saas.user.domain.po.EnterpriseApplication;
import com.saas.user.domain.vo.MemberVO;

/**
 * 企业入驻申请与账号注册业务。
 */
public interface IEnterpriseApplicationService extends IService<EnterpriseApplication> {

    /** 企业管理员注册并提交入驻申请，审核通过前不创建企业。 */
    Long submit(EnterpriseApplyDTO dto);

    /** 已登录用户直接提交入驻申请（不重复创建账号）。 */
    Long submitForCurrentUser(EnterpriseCompanyDTO dto);

    /** 查询当前登录用户最近一次入驻申请。 */
    EnterpriseApplicationVO myApplication();

    /** 平台审核列表。 */
    PageDTO<EnterpriseApplicationVO> page(PageQuery query, Integer status, String keyword);

    /** 审核通过：创建租户、管理员角色并绑定申请人，返回租户 ID。 */
    Long approve(Long id, Long reviewBy);

    /** 审核驳回：记录原因，不创建企业。 */
    boolean reject(Long id, String reason, Long reviewBy);

    /** 为指定用户创建企业并绑定为企业管理员（审核通过或平台直接建企时调用）。 */
    Long createTenantForUser(Long userId, String companyName, String companyCode, String contactName, String contactPhone);

    /** 员工注册：创建账号并凭邀请码直接加入企业。 */
    MemberVO registerEmployee(EmployeeRegisterDTO dto);
}