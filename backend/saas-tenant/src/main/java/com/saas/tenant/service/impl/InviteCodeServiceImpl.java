package com.saas.tenant.service.impl;

import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.client.MemberClient;
import com.saas.api.dto.plan.SubscriptionDTO;
import com.saas.api.dto.stat.MemberStatDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.tenant.domain.dto.InviteCodeFormDTO;
import com.saas.tenant.domain.po.InviteCode;
import com.saas.tenant.domain.vo.InviteCodeVO;
import com.saas.tenant.mapper.InviteCodeMapper;
import com.saas.tenant.service.IInviteCodeService;
import com.saas.tenant.service.ISubscriptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 邀请码业务实现。
 * <p>邀请码由企业管理员生成，员工凭码入企。码的可用性由状态、有效期、使用次数三方面共同决定。</p>
 */
@Service
@RequiredArgsConstructor
public class InviteCodeServiceImpl extends ServiceImpl<InviteCodeMapper, InviteCode> implements IInviteCodeService {

    /** 邀请码状态：1启用 */
    private static final int STATUS_ENABLED = 1;
    /** 邀请码长度 */
    private static final int CODE_LENGTH = 8;
    /** 订阅状态：1 生效 */
    private static final int SUBSCRIPTION_STATUS_ACTIVE = 1;

    private final ISubscriptionService subscriptionService;
    private final MemberClient memberClient;

    @Override
    @Transactional
    public InviteCodeVO createInviteCode(InviteCodeFormDTO dto) {
        // 生成邀请码必须处于某个企业上下文（企业管理员操作）
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文，无法生成邀请码");
        }

        // 邀请名额来自企业已购买的席位，剩余席位不足时不允许生成邀请码
        int remainingSeats = resolveRemainingSeats(tenantId);
        int maxTimes = dto.getMaxTimes() == null ? 0 : dto.getMaxTimes();
        if (maxTimes <= 0) {
            throw new BizException("邀请人数必须大于 0");
        }
        if (maxTimes > remainingSeats) {
            throw new BizException("邀请人数超出剩余席位，当前最多可邀请 " + remainingSeats + " 人");
        }

        String code = generateUniqueCode();
        InviteCode entity = new InviteCode()
                .setTenantId(tenantId)
                .setCode(code)
                .setDepartmentId(dto.getDepartmentId())
                .setRoleId(dto.getRoleId())
                .setMaxTimes(maxTimes)
                .setUsedTimes(0)
                .setExpireTime(dto.getExpireTime())
                .setStatus(STATUS_ENABLED)
                .setCreateBy(UserContext.getUser());
        save(entity);

        InviteCodeVO vo = new InviteCodeVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    /**
     * 计算企业剩余可邀请席位：已购席位减去当前启用状态成员数。
     * <p>未购买订阅或订阅已到期的企业不能生成邀请码，必须先续费或升级。</p>
     */
    private int resolveRemainingSeats(Long tenantId) {
        SubscriptionDTO subscription = subscriptionService.current(tenantId);
        if (subscription == null || subscription.getSeats() == null || subscription.getSeats() <= 0) {
            throw new BizException("企业尚未购买员工席位，请先订阅套餐");
        }
        if (subscription.getStatus() == null || subscription.getStatus() != SUBSCRIPTION_STATUS_ACTIVE) {
            throw new BizException("订阅已到期，请续费后再邀请员工");
        }
        R<MemberStatDTO> statResult = memberClient.stats(tenantId);
        long activeMembers = 0L;
        if (statResult != null && statResult.getCode() == 200 && statResult.getData() != null
                && statResult.getData().getTotalMembers() != null) {
            activeMembers = statResult.getData().getTotalMembers();
        }
        int seatLimit = subscription.getPendingSeats() == null
                ? subscription.getSeats() : Math.min(subscription.getSeats(), subscription.getPendingSeats());
        int remaining = seatLimit - (int) activeMembers;
        if (remaining <= 0) {
            throw new BizException("席位已用完（已用 " + activeMembers + " / 可用 " + seatLimit
                    + "），请先升级套餐或购买更多席位");
        }
        return remaining;
    }

    /** 生成全局唯一的随机大写邀请码：碰撞时重新生成。 */
    private String generateUniqueCode() {
        while (true) {
            String code = RandomUtil.randomStringUpper(CODE_LENGTH);
            long existing = lambdaQuery().eq(InviteCode::getCode, code).count();
            if (existing == 0) {
                return code;
            }
        }
    }

    @Override
    public PageDTO<InviteCodeVO> pageInviteCodes(PageQuery query) {
        Page<InviteCode> page = lambdaQuery()
                .orderByDesc(InviteCode::getCreateTime)
                .page(new Page<>(query.getPageNo(), query.getPageSize()));

        List<InviteCodeVO> list = new ArrayList<>();
        for (InviteCode code : page.getRecords()) {
            InviteCodeVO vo = new InviteCodeVO();
            BeanUtils.copyProperties(code, vo);
            list.add(vo);
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    @Override
    public InviteCode validateInviteCode(String code) {
        // 邀请码在入企前还没有租户上下文，因此忽略租户条件查询
        InviteCode invite = baseMapper.selectByCodeIgnoreTenant(code);
        if (invite == null) {
            throw new BizException("邀请码不存在");
        }
        checkStatus(invite);
        checkExpire(invite);
        checkUsageLimit(invite);
        return invite;
    }

    /** 校验状态：只有启用状态的邀请码可用。 */
    private void checkStatus(InviteCode invite) {
        if (invite.getStatus() == null || invite.getStatus() != STATUS_ENABLED) {
            throw new BizException("邀请码已停用");
        }
    }

    /** 校验有效期：过期时间早于当前时间即已过期；未设置过期时间视为永久有效。 */
    private void checkExpire(InviteCode invite) {
        if (invite.getExpireTime() != null && invite.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new BizException("邀请码已过期");
        }
    }

    /** 校验使用次数：maxTimes 为 0 或空表示不限次数。 */
    private void checkUsageLimit(InviteCode invite) {
        boolean unlimited = invite.getMaxTimes() == null || invite.getMaxTimes() <= 0;
        if (unlimited) {
            return;
        }
        int usedTimes = invite.getUsedTimes() == null ? 0 : invite.getUsedTimes();
        if (usedTimes >= invite.getMaxTimes()) {
            throw new BizException("邀请码使用次数已达上限");
        }
    }

    @Override
    @Transactional
    public InviteCode useInviteCode(String code) {
        // 先做基础校验，给出明确的错误信息
        InviteCode invite = validateInviteCode(code);

        // 真正占用次数依赖数据库原子更新（UPDATE ... WHERE used_times < max_times），
        // 并发下只有成功更新的一方能拿到名额，因此这里不能只依赖前面的校验结果。
        int updatedRows = baseMapper.incrementUsedTimes(code);
        if (updatedRows == 0) {
            throw new BizException("邀请码使用次数已达上限");
        }

        int usedTimes = invite.getUsedTimes() == null ? 0 : invite.getUsedTimes();
        invite.setUsedTimes(usedTimes + 1);
        return invite;
    }
}
