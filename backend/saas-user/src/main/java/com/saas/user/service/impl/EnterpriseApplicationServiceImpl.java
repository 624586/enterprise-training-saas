package com.saas.user.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.client.RoleClient;
import com.saas.api.client.TenantClient;
import com.saas.api.dto.tenant.CreateTenantDTO;
import com.saas.api.dto.user.EnterpriseApplicationVO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.user.domain.dto.EmployeeRegisterDTO;
import com.saas.user.domain.dto.EnterpriseApplyDTO;
import com.saas.user.domain.dto.EnterpriseCompanyDTO;
import com.saas.user.domain.dto.RegisterDTO;
import com.saas.user.domain.po.EnterpriseApplication;
import com.saas.user.domain.po.Member;
import com.saas.user.domain.po.User;
import com.saas.user.domain.vo.MemberVO;
import com.saas.user.mapper.EnterpriseApplicationMapper;
import com.saas.user.service.IEnterpriseApplicationService;
import com.saas.user.service.IMemberService;
import com.saas.user.service.IUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 企业入驻申请与企业管理员、员工注册业务实现。
 * <p>核心约束：企业管理员必须先提交申请，平台审核通过后才创建企业并绑定为该企业管理员，
 * 申请人无法自行建企；员工注册必须携带有效的企业邀请码。</p>
 */
@Service
@RequiredArgsConstructor
public class EnterpriseApplicationServiceImpl
        extends ServiceImpl<EnterpriseApplicationMapper, EnterpriseApplication>
        implements IEnterpriseApplicationService {

    /** 待审核 */
    private static final int STATUS_PENDING = 0;
    /** 已通过 */
    private static final int STATUS_APPROVED = 1;
    /** 已驳回 */
    private static final int STATUS_REJECTED = 2;
    /** 成员状态：正常 */
    private static final int MEMBER_STATUS_NORMAL = 1;
    /** 驳回原因最大长度，与数据库字段保持一致 */
    private static final int MAX_REJECT_REASON_LENGTH = 200;

    private final IUserService userService;
    private final IMemberService memberService;
    private final TenantClient tenantClient;
    private final RoleClient roleClient;

    @Override
    @Transactional
    public Long submit(EnterpriseApplyDTO dto) {
        requireText(dto.getCompanyName(), "请输入企业名称");
        requireText(dto.getCompanyCode(), "请输入企业编码");
        requireText(dto.getContactName(), "请输入联系人姓名");
        requireText(dto.getContactPhone(), "请输入联系电话");

        // 先创建全局账号；手机号已注册时直接失败，不会留下申请记录
        Long userId = userService.register(new RegisterDTO()
                .setName(dto.getName())
                .setPhone(dto.getPhone())
                .setPassword(dto.getPassword()));

        EnterpriseApplication application = new EnterpriseApplication()
                .setApplicantUserId(userId)
                .setCompanyName(dto.getCompanyName().trim())
                .setCompanyCode(dto.getCompanyCode().trim())
                .setContactName(dto.getContactName().trim())
                .setContactPhone(dto.getContactPhone().trim())
                .setIndustry(dto.getIndustry())
                .setEmployeeScale(dto.getEmployeeScale())
                .setCity(dto.getCity())
                .setAddress(dto.getAddress())
                .setSocialCreditCode(dto.getSocialCreditCode())
                .setRemark(dto.getRemark())
                .setStatus(STATUS_PENDING);
        save(application);
        return application.getId();
    }

    /**
     * 已登录用户直接提交入驻申请，不重复创建账号。驳回后可再次提交。
     */
    @Override
    @Transactional
    public Long submitForCurrentUser(EnterpriseCompanyDTO dto) {
        Long userId = UserContext.getUser();
        if (userId == null) {
            throw new BizException(401, "请先登录");
        }
        if (userService.getById(userId) == null) {
            throw new BizException("用户不存在");
        }

        // 已有待审核申请时不重复提交，避免平台看到重复记录
        long pendingCount = lambdaQuery()
                .eq(EnterpriseApplication::getApplicantUserId, userId)
                .eq(EnterpriseApplication::getStatus, STATUS_PENDING)
                .count();
        if (pendingCount > 0) {
            throw new BizException("已有待审核的入驻申请，请等待平台审核");
        }

        EnterpriseApplication application = new EnterpriseApplication()
                .setApplicantUserId(userId)
                .setCompanyName(dto.getCompanyName().trim())
                .setCompanyCode(dto.getCompanyCode().trim())
                .setContactName(dto.getContactName().trim())
                .setContactPhone(dto.getContactPhone().trim())
                .setIndustry(dto.getIndustry())
                .setEmployeeScale(dto.getEmployeeScale())
                .setCity(dto.getCity())
                .setAddress(dto.getAddress())
                .setSocialCreditCode(dto.getSocialCreditCode())
                .setRemark(dto.getRemark())
                .setStatus(STATUS_PENDING);
        save(application);
        return application.getId();
    }

    @Override
    public EnterpriseApplicationVO myApplication() {
        Long userId = UserContext.getUser();
        if (userId == null) {
            throw new BizException(401, "请先登录");
        }
        EnterpriseApplication application = lambdaQuery()
                .eq(EnterpriseApplication::getApplicantUserId, userId)
                .orderByDesc(EnterpriseApplication::getCreateTime)
                .last("limit 1")
                .one();
        if (application == null) {
            return null;
        }
        return toVO(application, userService.getById(application.getApplicantUserId()));
    }

    @Override
    public PageDTO<EnterpriseApplicationVO> page(PageQuery query, Integer status, String keyword) {
        Page<EnterpriseApplication> page = lambdaQuery()
                .eq(status != null, EnterpriseApplication::getStatus, status)
                .and(StringUtils.hasText(keyword), wrapper -> wrapper
                        .like(EnterpriseApplication::getCompanyName, keyword)
                        .or().like(EnterpriseApplication::getCompanyCode, keyword)
                        .or().like(EnterpriseApplication::getContactName, keyword)
                        .or().like(EnterpriseApplication::getContactPhone, keyword))
                .orderByAsc(EnterpriseApplication::getStatus)
                .orderByDesc(EnterpriseApplication::getCreateTime)
                .page(new Page<>(query.getPageNo(), query.getPageSize()));

        List<EnterpriseApplicationVO> list = new ArrayList<>();
        for (EnterpriseApplication application : page.getRecords()) {
            list.add(toVO(application, userService.getById(application.getApplicantUserId())));
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    @Override
    @Transactional
    public Long approve(Long id, Long reviewBy) {
        EnterpriseApplication application = requirePending(id);
        Long tenantId = createTenantForUser(
                application.getApplicantUserId(),
                application.getCompanyName(),
                application.getCompanyCode(),
                application.getContactName(),
                application.getContactPhone());

        application.setStatus(STATUS_APPROVED)
                .setTenantId(tenantId)
                .setReviewBy(reviewBy)
                .setReviewTime(LocalDateTime.now())
                .setRejectReason(null);
        updateById(application);
        return tenantId;
    }

    /**
     * 为指定用户创建企业并绑定为企业管理员。
     * <p>审核通过时调用；平台管理员也可直接为已有用户建企，测试脚本走这条合规路径。</p>
     */
    @Override
    @Transactional
    public Long createTenantForUser(Long userId, String companyName, String companyCode,
                                    String contactName, String contactPhone) {
        CreateTenantDTO tenant = new CreateTenantDTO();
        tenant.setName(companyName);
        tenant.setCode(companyCode);
        tenant.setContactName(contactName);
        tenant.setContactPhone(contactPhone);
        R<Long> createResult = tenantClient.createTenant(tenant);
        if (createResult == null || createResult.getCode() != 200 || createResult.getData() == null) {
            throw new BizException(createResult == null ? "企业创建失败" : createResult.getMsg());
        }
        Long tenantId = createResult.getData();

        R<Long> roleResult = roleClient.getOrCreateAdmin(tenantId);
        if (roleResult == null || roleResult.getCode() != 200 || roleResult.getData() == null) {
            throw new BizException(roleResult == null ? "管理员角色创建失败" : roleResult.getMsg());
        }

        // member 表带 tenant_id，多租户插件依赖上下文写入，因此需要临时切换
        TenantContext.setTenant(tenantId);
        try {
            Member member = new Member()
                    .setTenantId(tenantId)
                    .setUserId(userId)
                    .setRoleId(roleResult.getData())
                    .setStatus(MEMBER_STATUS_NORMAL)
                    .setJoinTime(LocalDateTime.now());
            memberService.save(member);
        } finally {
            TenantContext.removeTenant();
        }
        return tenantId;
    }

    @Override
    @Transactional
    public boolean reject(Long id, String reason, Long reviewBy) {
        EnterpriseApplication application = requirePending(id);
        String text = StringUtils.hasText(reason) ? reason.trim() : "资料不完整，请补充后重新提交";
        if (text.length() > MAX_REJECT_REASON_LENGTH) {
            text = text.substring(0, MAX_REJECT_REASON_LENGTH);
        }
        application.setStatus(STATUS_REJECTED)
                .setRejectReason(text)
                .setReviewBy(reviewBy)
                .setReviewTime(LocalDateTime.now());
        return updateById(application);
    }

    @Override
    @Transactional
    public MemberVO registerEmployee(EmployeeRegisterDTO dto) {
        Long userId = userService.register(new RegisterDTO()
                .setName(dto.getName())
                .setPhone(dto.getPhone())
                .setPassword(dto.getPassword()));
        // 邀请码无效或席位已满时抛异常，事务回滚，账号不会残留
        return memberService.joinForUser(userId, dto.getInviteCode());
    }

    /** 审核前校验申请存在且仍处于待审核状态，避免重复审批。 */
    private EnterpriseApplication requirePending(Long id) {
        EnterpriseApplication application = getById(id);
        if (application == null) {
            throw new BizException("申请不存在");
        }
        if (application.getStatus() == null || application.getStatus() != STATUS_PENDING) {
            throw new BizException("该申请已处理，不能重复审核");
        }
        return application;
    }

    private void requireText(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BizException(message);
        }
    }

    private EnterpriseApplicationVO toVO(EnterpriseApplication application, User applicant) {
        EnterpriseApplicationVO vo = new EnterpriseApplicationVO();
        BeanUtils.copyProperties(application, vo);
        if (applicant != null) {
            vo.setApplicantName(applicant.getName());
            vo.setApplicantPhone(applicant.getPhone());
        }
        return vo;
    }
}