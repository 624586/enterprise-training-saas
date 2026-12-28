package com.saas.user.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.client.RoleClient;
import com.saas.api.client.SubscriptionClient;
import com.saas.api.client.TenantClient;
import com.saas.api.dto.plan.SubscriptionDTO;
import com.saas.api.dto.stat.MemberSimpleDTO;
import com.saas.api.dto.stat.MemberStatDTO;
import com.saas.api.dto.tenant.CreateTenantDTO;
import com.saas.api.dto.tenant.InviteCodeDTO;
import com.saas.api.dto.tenant.TenantSimpleDTO;
import com.saas.api.dto.user.MemberOptionDTO;
import com.saas.api.dto.user.MemberTenantDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.user.domain.dto.JoinDTO;
import com.saas.user.domain.dto.MemberImportDTO;
import com.saas.user.domain.dto.MemberUpdateDTO;
import com.saas.user.domain.dto.RegisterDTO;
import com.saas.user.domain.dto.ResetPasswordDTO;
import com.saas.user.domain.po.Member;
import com.saas.user.domain.po.User;
import com.saas.user.domain.vo.MemberImportResultVO;
import com.saas.user.domain.vo.MemberVO;
import com.saas.user.mapper.MemberMapper;
import com.saas.user.service.IDepartmentService;
import com.saas.user.service.IMemberService;
import com.saas.user.service.IUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * 企业成员业务实现。
 */
@Service
@RequiredArgsConstructor
public class MemberServiceImpl extends ServiceImpl<MemberMapper, Member> implements IMemberService {

    private static final DefaultRedisScript<Long> RELEASE_LOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);

    private final TenantClient tenantClient;
    private final RoleClient roleClient;
    private final SubscriptionClient subscriptionClient;
    private final IDepartmentService departmentService;
    private final IUserService userService;
    private final StringRedisTemplate redisTemplate;

    @Override
    @Transactional
    public MemberVO join(JoinDTO dto) {
        Long userId = UserContext.getUser();
        if (userId == null) {
            throw new BizException(401, "请先登录");
        }
        return joinForUser(userId, dto.getInviteCode());
    }

    /**
     * 指定用户凭邀请码加入企业。
     * <p>已登录用户加入企业，与员工注册后自动入企，共用这段校验与写入逻辑。</p>
     */
    @Override
    @Transactional
    public MemberVO joinForUser(Long userId, String inviteCode) {
        if (userId == null) {
            throw new BizException(401, "请先登录");
        }
        R<InviteCodeDTO> validateResult = tenantClient.validateInviteCode(inviteCode);
        if (validateResult == null || validateResult.getCode() != 200 || validateResult.getData() == null) {
            throw new BizException(validateResult == null ? "邀请码校验失败" : validateResult.getMsg());
        }
        Long tenantId = validateResult.getData().getTenantId();
        ensureTenantUsable(tenantId);
        return withSeatLock(tenantId, () -> {
            TenantContext.setTenant(tenantId);
            try {
                long exists = lambdaQuery().eq(Member::getUserId, userId).count();
                if (exists > 0) {
                    throw new BizException("你已加入该企业");
                }
                checkSeatCapacity(tenantId, 1);
                R<InviteCodeDTO> usedResult = tenantClient.useInviteCode(inviteCode);
                if (usedResult == null || usedResult.getCode() != 200 || usedResult.getData() == null) {
                    throw new BizException(usedResult == null ? "邀请码使用失败" : usedResult.getMsg());
                }
                InviteCodeDTO invite = usedResult.getData();
                Long roleId = invite.getRoleId();
                if (roleId == null) {
                    R<Long> roleResult = roleClient.getOrCreateDefault(tenantId);
                    if (roleResult != null && roleResult.getCode() == 200) {
                        roleId = roleResult.getData();
                    }
                }
                Member member = new Member()
                        .setTenantId(tenantId)
                        .setUserId(userId)
                        .setDepartmentId(invite.getDepartmentId())
                        .setRoleId(roleId)
                        .setStatus(1)
                        .setJoinTime(LocalDateTime.now());
                save(member);
                MemberVO vo = new MemberVO();
                BeanUtils.copyProperties(member, vo);
                return vo;
            } finally {
                TenantContext.removeTenant();
            }
        });
    }

    @Override
    @Transactional
    public MemberVO createEnterprise(CreateTenantDTO dto) {
        Long userId = UserContext.getUser();
        if (userId == null) {
            throw new BizException(401, "请先登录");
        }
        // 自助建企通道已关闭：企业只能由平台审核入驻申请后创建
        throw new BizException("企业需通过平台审核后创建，请使用企业管理员注册并提交入驻申请");
    }

    @Override
    @Transactional
    public MemberImportResultVO importMembers(MemberImportDTO dto) {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        ensureTenantUsable(tenantId);
        return withSeatLock(tenantId, () -> doImportMembers(tenantId, dto));
    }

    private MemberImportResultVO doImportMembers(Long tenantId, MemberImportDTO dto) {
        MemberImportResultVO result = new MemberImportResultVO();
        result.setTotal(dto.getMembers().size());
        Long defaultRoleId = dto.getRoleId();
        if (defaultRoleId == null) {
            R<Long> roleResult = roleClient.getOrCreateDefault(tenantId);
            if (roleResult != null && roleResult.getCode() == 200) {
                defaultRoleId = roleResult.getData();
            }
        }
        Set<String> phones = new HashSet<>();
        for (MemberImportDTO.ImportItem item : dto.getMembers()) {
            String phone = item.getPhone() == null ? "" : item.getPhone().trim();
            if (phone.isEmpty() || !phones.add(phone)) {
                result.setSkipped(result.getSkipped() + 1);
                result.getErrors().add("手机号为空或重复：" + phone);
                continue;
            }
            try {
                Long departmentId = item.getDepartmentId() == null ? dto.getDepartmentId() : item.getDepartmentId();
                if (departmentId != null && departmentService.getById(departmentId) == null) {
                    throw new BizException("部门不存在：" + departmentId);
                }
                User user = userService.getByPhone(phone);
                if (user != null) {
                    long exists = lambdaQuery().eq(Member::getUserId, user.getId()).count();
                    if (exists > 0) {
                        result.setSkipped(result.getSkipped() + 1);
                        continue;
                    }
                } else {
                    RegisterDTO register = new RegisterDTO();
                    register.setPhone(phone);
                    register.setName(item.getName());
                    // 新建员工账号必须由操作者提供初始密码，不使用共享默认密码。
                    String initialPassword = item.getPassword();
                    if (initialPassword == null || initialPassword.trim().length() < 6) {
                        throw new BizException("新员工需要提供至少 6 位初始密码");
                    }
                    register.setPassword(initialPassword.trim());
                    Long userId = userService.register(register);
                    user = userService.getById(userId);
                }
                checkSeatCapacity(tenantId, 1);
                Member member = new Member()
                        .setTenantId(tenantId)
                        .setUserId(user.getId())
                        .setDepartmentId(departmentId)
                        .setRoleId(item.getRoleId() == null ? defaultRoleId : item.getRoleId())
                        .setEmployeeNo(item.getEmployeeNo())
                        .setStatus(item.getStatus() == null ? 1 : item.getStatus())
                        .setJoinTime(LocalDateTime.now());
                save(member);
                result.setSuccess(result.getSuccess() + 1);
            } catch (Exception e) {
                result.setFailed(result.getFailed() + 1);
                result.getErrors().add(item.getName() + "(" + phone + ")：" + e.getMessage());
            }
        }
        return result;
    }

    @Override
    @Transactional
    public boolean resetPassword(Long id, ResetPasswordDTO dto) {
        Member member = getById(id);
        if (member == null) {
            throw new BizException("成员不存在");
        }
        return userService.resetPassword(member.getUserId(), dto.getPassword());
    }

    @Override
    public List<Long> employeeIds(Long tenantId, Long departmentId) {
        return baseMapper.selectEmployeeIds(tenantId, departmentId);
    }

    @Override
    public MemberStatDTO stats(Long tenantId) {
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        List<MemberSimpleDTO> members = baseMapper.selectMemberStats(tenantId);
        MemberStatDTO stat = new MemberStatDTO();
        stat.setTotalMembers((long) members.size());
        stat.setMembers(members);
        stat.setDepartments(baseMapper.selectDepartmentStats(tenantId));
        return stat;
    }

    @Override
    public MemberSimpleDTO getMember(Long tenantId, Long userId) {
        return baseMapper.selectMemberInfo(tenantId, userId);
    }

    @Override
    @Transactional
    public boolean updateMember(Long id, MemberUpdateDTO dto) {
        Member member = getById(id);
        if (member == null) {
            throw new BizException("成员不存在");
        }
        if (dto.getDepartmentId() != null && departmentService.getById(dto.getDepartmentId()) == null) {
            throw new BizException("部门不存在");
        }
        if (dto.getStatus() != null && dto.getStatus() != 0 && dto.getStatus() != 1) {
            throw new BizException("成员状态仅支持0禁用、1正常");
        }
        if (dto.getStatus() != null && dto.getStatus() == 1 && member.getStatus() != null && member.getStatus() == 0) {
            withSeatLock(member.getTenantId(), () -> {
                checkSeatCapacity(member.getTenantId(), 1);
                return null;
            });
        }
        if (dto.getDepartmentId() != null) {
            member.setDepartmentId(dto.getDepartmentId());
        }
        if (dto.getRoleId() != null) {
            member.setRoleId(dto.getRoleId());
        }
        if (dto.getEmployeeNo() != null) {
            member.setEmployeeNo(dto.getEmployeeNo());
        }
        if (dto.getStatus() != null) {
            member.setStatus(dto.getStatus());
        }
        return updateById(member);
    }

    @Override
    @Transactional
    public boolean removeMember(Long id) {
        Member member = getById(id);
        if (member == null) {
            throw new BizException("成员不存在");
        }
        return removeById(id);
    }

    @Override
    public List<MemberTenantDTO> myTenants(Long userId) {
        if (userId == null) {
            throw new BizException(401, "请先登录");
        }
        return baseMapper.selectTenantContexts(userId);
    }

    @Override
    public List<MemberOptionDTO> memberOptions(Long tenantId) {
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        return baseMapper.selectMemberOptions(tenantId);
    }

    @Override
    public PageDTO<MemberVO> pageMembers(PageQuery query) {
        Page<Member> page = lambdaQuery()
                .orderByDesc(Member::getJoinTime)
                .page(new Page<>(query.getPageNo(), query.getPageSize()));
        List<MemberVO> list = new ArrayList<>();
        for (Member member : page.getRecords()) {
            MemberVO vo = new MemberVO();
            BeanUtils.copyProperties(member, vo);
            list.add(vo);
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    private void ensureTenantUsable(Long tenantId) {
        R<List<TenantSimpleDTO>> result = tenantClient.getTenants(Collections.singletonList(tenantId));
        if (result == null || result.getCode() != 200 || result.getData() == null || result.getData().isEmpty()) {
            throw new BizException("企业不存在或不可用");
        }
        TenantSimpleDTO tenant = result.getData().get(0);
        if (tenant.getStatus() != null && tenant.getStatus() != 0 && tenant.getStatus() != 1) {
            throw new BizException("企业已停用或欠费");
        }
        if (tenant.getExpireTime() != null && tenant.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new BizException("企业订阅已到期");
        }
    }

    private void checkSeatCapacity(Long tenantId, int addingSeats) {
        R<SubscriptionDTO> result = subscriptionClient.current(tenantId);
        if (result == null || result.getCode() != 200 || result.getData() == null) {
            throw new BizException("企业尚未购买员工席位，请先订阅套餐");
        }
        SubscriptionDTO subscription = result.getData();
        if (subscription.getStatus() == null || subscription.getStatus() != 1) {
            throw new BizException("订阅已到期，请续费后再添加成员");
        }
        if (subscription.getSeats() == null || subscription.getSeats() <= 0) {
            throw new BizException("企业席位不足，请先购买");
        }
        long activeSeats = lambdaQuery()
                .eq(Member::getTenantId, tenantId)
                .eq(Member::getStatus, 1)
                .count();
        int limit = subscription.getPendingSeats() == null
                ? subscription.getSeats() : Math.min(subscription.getSeats(), subscription.getPendingSeats());
        if (activeSeats + addingSeats > limit) {
            throw new BizException("企业席位已满，当前 " + activeSeats + "/" + limit + "，请联系管理员升级套餐");
        }
    }

    /**
     * 在席位分布式锁内执行校验与写入，防止并发加入导致超出套餐席位。
     * <p>锁为 Redis SETNX，带 15 秒过期，防止进程崩溃后死锁；获取锁最多等待 5 秒。
     * 释放时使用 Lua 脚本比对 token，只释放自己持有的锁，避免误删其他请求的锁。</p>
     */
    private <T> T withSeatLock(Long tenantId, Supplier<T> action) {
        String key = "tenant:seat-lock:" + tenantId;
        String token = UUID.randomUUID().toString();
        acquireSeatLock(key, token);
        try {
            return action.get();
        } finally {
            redisTemplate.execute(RELEASE_LOCK_SCRIPT, Collections.singletonList(key), token);
        }
    }

    /** 轮询获取席位锁：每 100 毫秒重试一次，超过 5 秒仍未获取则放弃。 */
    private void acquireSeatLock(String key, String token) {
        long deadline = System.currentTimeMillis() + 5_000L;
        while (System.currentTimeMillis() < deadline) {
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, token, Duration.ofSeconds(15));
            if (Boolean.TRUE.equals(acquired)) {
                return;
            }
            sleepBeforeRetry();
        }
        throw new BizException("企业成员正在变更，请稍后重试");
    }

    /** 等待一小段时间再重试获取锁。线程被中断时恢复中断标记并抛出业务异常。 */
    private void sleepBeforeRetry() {
        try {
            Thread.sleep(100L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BizException("席位校验被中断");
        }
    }
}
