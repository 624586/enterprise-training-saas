package com.saas.auth.service.impl;

import cn.hutool.crypto.digest.BCrypt;
import com.saas.api.client.MemberClient;
import com.saas.api.client.TenantClient;
import com.saas.api.client.UserClient;
import com.saas.api.dto.auth.RoleDTO;
import com.saas.api.dto.auth.TenantAccessDTO;
import com.saas.api.dto.auth.UserAccessContextDTO;
import com.saas.api.dto.tenant.TenantSimpleDTO;
import com.saas.api.dto.user.MemberTenantDTO;
import com.saas.api.dto.user.UserAuthDTO;
import com.saas.api.dto.user.UserProfileDTO;
import com.saas.auth.domain.dto.LoginDTO;
import com.saas.auth.domain.po.Role;
import com.saas.auth.domain.vo.LoginVO;
import com.saas.auth.mapper.RoleMapper;
import com.saas.auth.service.IAuthService;
import com.saas.auth.service.IRoleService;
import com.saas.auth.utils.JwtUtil;
import com.saas.common.domain.R;
import com.saas.common.exception.BizException;
import com.saas.common.utils.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 认证业务实现：登录、登出、当前身份上下文。
 * <p>登录成功后把 JWT 标识（jti）写入 Redis，网关据此判断令牌是否仍有效；
 * 登出或修改密码时删除该标识即可让令牌失效。</p>
 * <p>用户可能属于多个企业，身份上下文需要汇总每个企业的角色，并决定默认进入管理端还是员工端。</p>
 */
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements IAuthService {

    /** 用户状态：1正常 */
    private static final int USER_STATUS_NORMAL = 1;
    /** 默认角色编码与前端分区 */
    private static final String ROLE_MEMBER = "member";
    private static final String REALM_ONBOARDING = "onboarding";
    private static final String REALM_ADMIN = "admin";
    private static final String REALM_EMPLOYEE = "employee";
    private static final String PLATFORM_ROLE_NONE = "NONE";

    private final UserClient userClient;
    private final MemberClient memberClient;
    private final TenantClient tenantClient;
    private final RoleMapper roleMapper;
    private final IRoleService roleService;
    private final JwtUtil jwtUtil;
    private final StringRedisTemplate redisTemplate;

    // ==================== 登录与登出 ====================

    @Override
    public LoginVO login(LoginDTO dto) {
        UserAuthDTO user = loadUserForLogin(dto.getPhone());
        // 先判断禁用，再校验密码：被禁用的账号不做密码比对
        if (user.getStatus() != null && user.getStatus() != USER_STATUS_NORMAL) {
            throw new BizException("账号已被禁用");
        }
        if (!BCrypt.checkpw(dto.getPassword(), user.getPassword())) {
            throw new BizException("手机号或密码错误");
        }

        String[] tokenAndJti = jwtUtil.createToken(user.getId(), user.getName(), user.getPlatformRole());
        String token = tokenAndJti[0];
        String jti = tokenAndJti[1];
        // 记录当前有效 jti，过期时间与令牌一致
        redisTemplate.opsForValue().set("auth:jti:" + user.getId(), jti,
                Duration.ofSeconds(jwtUtil.getTtlSeconds()));

        UserAccessContextDTO context = buildContext(user.getId(), user.getName(), user.getPlatformRole());
        LoginVO vo = new LoginVO();
        vo.setToken(token);
        vo.setUserId(user.getId());
        vo.setName(user.getName());
        vo.setRealm(context.getDefaultRealm());
        vo.setDefaultTenantId(context.getDefaultTenantId());
        vo.setPlatformRole(context.getPlatformRole());
        vo.setRoles(context.getRoles());
        vo.setTenants(context.getTenants());
        return vo;
    }

    /** 按手机号查询用户认证信息；用户不存在与密码错误统一提示，避免暴露账号是否存在。 */
    private UserAuthDTO loadUserForLogin(String phone) {
        R<UserAuthDTO> result = userClient.getByPhone(phone);
        if (result == null || result.getCode() != 200 || result.getData() == null) {
            throw new BizException("手机号或密码错误");
        }
        return result.getData();
    }

    @Override
    public void logout() {
        Long userId = UserContext.getUser();
        if (userId != null) {
            redisTemplate.delete("auth:jti:" + userId);
        }
    }

    // ==================== 身份上下文 ====================

    @Override
    public UserAccessContextDTO context() {
        Long userId = UserContext.getUser();
        if (userId == null) {
            throw new BizException(401, "请先登录");
        }
        String name = "";
        String platformRole = PLATFORM_ROLE_NONE;
        R<UserProfileDTO> profileResult = userClient.getProfile(userId);
        if (profileResult != null && profileResult.getCode() == 200 && profileResult.getData() != null) {
            name = profileResult.getData().getName();
            platformRole = profileResult.getData().getPlatformRole();
        }
        return buildContext(userId, name, platformRole);
    }

    @Override
    public List<TenantAccessDTO> myTenants() {
        return context().getTenants();
    }

    /**
     * 汇总用户在各企业中的身份。
     * <ol>
     *   <li>查询成员关系，没有任何企业时进入 onboarding（引导页）；</li>
     *   <li>批量加载企业与角色信息，组装每个企业的访问记录；</li>
     *   <li>按“员工在后、管理员在前、企业名排序”排列，并决定默认企业与默认分区。</li>
     * </ol>
     */
    private UserAccessContextDTO buildContext(Long userId, String name, String platformRole) {
        UserAccessContextDTO context = new UserAccessContextDTO();
        context.setUserId(userId);
        context.setName(name);
        context.setPlatformRole(platformRole == null ? PLATFORM_ROLE_NONE : platformRole);
        context.setRoles(new ArrayList<>());
        context.setTenants(new ArrayList<>());
        context.setDefaultRealm(REALM_ONBOARDING);

        List<MemberTenantDTO> memberships = loadMemberships(userId);
        if (memberships.isEmpty()) {
            return context;
        }

        Map<Long, TenantSimpleDTO> tenantMap = loadTenantMap(memberships);
        Map<Long, Role> roleMap = loadRoleMap(memberships);

        List<TenantAccessDTO> accesses = buildAccesses(memberships, tenantMap, roleMap);
        accesses.sort(accessComparator());

        context.setRoles(buildDistinctRoles(accesses));
        context.setTenants(accesses);
        if (accesses.isEmpty()) {
            return context;
        }
        context.setDefaultTenantId(accesses.get(0).getTenantId());
        boolean hasAdmin = hasAdminAccess(accesses);
        context.setDefaultRealm(hasAdmin ? REALM_ADMIN : REALM_EMPLOYEE);
        return context;
    }

    /** 查询用户的成员关系；查询失败或无数据时返回空列表。 */
    private List<MemberTenantDTO> loadMemberships(Long userId) {
        R<List<MemberTenantDTO>> result = memberClient.myTenants(userId);
        if (result == null || result.getCode() != 200 || result.getData() == null) {
            return Collections.emptyList();
        }
        return result.getData();
    }

    /** 批量查询成员所在企业，返回以企业 ID 为 key 的 Map（保留首次出现的顺序，重复时取第一条）。 */
    private Map<Long, TenantSimpleDTO> loadTenantMap(List<MemberTenantDTO> memberships) {
        List<Long> tenantIds = distinctNonNull(memberships, MemberTenantDTO::getTenantId);
        Map<Long, TenantSimpleDTO> tenantMap = new LinkedHashMap<>();
        if (tenantIds.isEmpty()) {
            return tenantMap;
        }
        R<List<TenantSimpleDTO>> result = tenantClient.getTenants(tenantIds);
        if (result == null || result.getCode() != 200 || result.getData() == null) {
            return tenantMap;
        }
        for (TenantSimpleDTO tenant : result.getData()) {
            tenantMap.putIfAbsent(tenant.getId(), tenant);
        }
        return tenantMap;
    }

    /** 批量查询成员的角色，返回以角色 ID 为 key 的 Map（重复时取第一条）。 */
    private Map<Long, Role> loadRoleMap(List<MemberTenantDTO> memberships) {
        List<Long> roleIds = distinctNonNull(memberships, MemberTenantDTO::getRoleId);
        Map<Long, Role> roleMap = new LinkedHashMap<>();
        if (roleIds.isEmpty()) {
            return roleMap;
        }
        for (Role role : roleMapper.selectByIdsIgnoreTenant(roleIds)) {
            roleMap.putIfAbsent(role.getId(), role);
        }
        return roleMap;
    }

    /**
     * 组装每个企业的访问记录。
     * 企业信息查不到（已删除等）时跳过该企业，不给出访问入口。
     */
    private List<TenantAccessDTO> buildAccesses(List<MemberTenantDTO> memberships,
                                                Map<Long, TenantSimpleDTO> tenantMap,
                                                Map<Long, Role> roleMap) {
        List<TenantAccessDTO> accesses = new ArrayList<>();
        for (MemberTenantDTO membership : memberships) {
            TenantSimpleDTO tenant = tenantMap.get(membership.getTenantId());
            if (tenant == null) {
                continue;
            }
            Role role = membership.getRoleId() == null ? null : roleMap.get(membership.getRoleId());
            String roleCode = role == null ? ROLE_MEMBER : role.getCode();
            ensureDefaultRolePermissions(tenant.getId(), roleCode);

            TenantAccessDTO access = new TenantAccessDTO();
            access.setTenantId(tenant.getId());
            access.setTenantName(tenant.getName());
            access.setTenantCode(tenant.getCode());
            access.setTenantLogo(tenant.getLogo());
            access.setTenantStatus(tenant.getStatus());
            access.setExpireTime(tenant.getExpireTime());
            access.setRoleId(membership.getRoleId());
            access.setRoleCode(roleCode);
            access.setRoleName(role == null ? "员工" : role.getName());
            access.setRealm(isAdminRole(roleCode) ? REALM_ADMIN : REALM_EMPLOYEE);
            accesses.add(access);
        }
        return accesses;
    }

    /**
     * 补齐历史角色缺失的默认权限，避免早期数据在 RBAC 开启后无法访问自身接口。
     * 普通员工补员工默认权限，管理角色补管理员权限。
     */
    private void ensureDefaultRolePermissions(Long tenantId, String roleCode) {
        if (ROLE_MEMBER.equals(roleCode)) {
            roleService.getOrCreateDefault(tenantId);
        } else if (isAdminRole(roleCode)) {
            roleService.getOrCreateAdmin(tenantId);
        }
    }

    /** 排序规则：管理员在前，员工在后；同类按企业名称字典序，名称为空的排在最后。 */
    private Comparator<TenantAccessDTO> accessComparator() {
        Comparator<TenantAccessDTO> byRealm = Comparator.comparing(
                (TenantAccessDTO item) -> REALM_EMPLOYEE.equals(item.getRealm()) ? 1 : 0);
        Comparator<TenantAccessDTO> byName = Comparator.comparing(
                TenantAccessDTO::getTenantName, Comparator.nullsLast(String::compareTo));
        return byRealm.thenComparing(byName);
    }

    /** 按角色编码去重生成角色列表，同一编码只保留第一次出现的角色。 */
    private List<RoleDTO> buildDistinctRoles(List<TenantAccessDTO> accesses) {
        Map<String, RoleDTO> rolesByCode = new LinkedHashMap<>();
        for (TenantAccessDTO access : accesses) {
            if (access.getRoleCode() == null || rolesByCode.containsKey(access.getRoleCode())) {
                continue;
            }
            RoleDTO roleDTO = new RoleDTO();
            roleDTO.setId(access.getRoleId());
            roleDTO.setTenantId(access.getTenantId());
            roleDTO.setName(access.getRoleName());
            roleDTO.setCode(access.getRoleCode());
            rolesByCode.put(access.getRoleCode(), roleDTO);
        }
        return new ArrayList<>(rolesByCode.values());
    }

    private boolean hasAdminAccess(List<TenantAccessDTO> accesses) {
        for (TenantAccessDTO access : accesses) {
            if (REALM_ADMIN.equals(access.getRealm())) {
                return true;
            }
        }
        return false;
    }

    /** 管理角色判断：角色编码包含 admin 或 manager（不区分大小写）。 */
    private boolean isAdminRole(String roleCode) {
        if (roleCode == null) {
            return false;
        }
        String code = roleCode.toLowerCase();
        return code.contains("admin") || code.contains("manager");
    }

    /** 提取列表中指定字段的非空去重值，保持首次出现的顺序。 */
    private <T, V> List<V> distinctNonNull(List<T> items, java.util.function.Function<T, V> getter) {
        Set<V> seen = new HashSet<>();
        List<V> values = new ArrayList<>();
        for (T item : items) {
            V value = getter.apply(item);
            if (value != null && seen.add(value)) {
                values.add(value);
            }
        }
        return values;
    }
}
