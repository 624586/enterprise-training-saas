package com.saas.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.auth.domain.dto.RoleFormDTO;
import com.saas.auth.domain.po.Permission;
import com.saas.auth.domain.po.Role;
import com.saas.auth.domain.po.RolePermission;
import com.saas.auth.domain.vo.RoleVO;
import com.saas.auth.mapper.PermissionMapper;
import com.saas.auth.mapper.RoleMapper;
import com.saas.auth.mapper.RolePermissionMapper;
import com.saas.auth.service.IRoleService;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 角色业务实现。
 * <p>角色通过角色-权限关联表授予权限。系统内置两类角色：
 * 员工角色（member）只包含学习类接口权限，企业管理员（tenant_admin）拥有全部权限。
 * 内置角色在首次需要时自动创建，并补齐权限。</p>
 */
@Service
@RequiredArgsConstructor
public class RoleServiceImpl extends ServiceImpl<RoleMapper, Role> implements IRoleService {

    /** 员工默认角色编码 */
    private static final String ROLE_CODE_MEMBER = "member";
    /** 企业管理员角色编码 */
    private static final String ROLE_CODE_ADMIN = "tenant_admin";

    /** 员工默认角色可访问的网关路径前缀（课程、学习、考试、消息、互动与搜索） */
    private static final List<String> MEMBER_PATHS = Arrays.asList(
            "/cs/**", "/ls/**", "/es/**", "/ms/**", "/rs/**", "/ss/**");

    private final RolePermissionMapper rolePermissionMapper;
    private final PermissionMapper permissionMapper;

    // ==================== 角色增删改查 ====================

    @Override
    @Transactional
    public Long createRole(RoleFormDTO dto) {
        Long tenantId = requireTenant();
        String code = dto.getCode().trim();
        checkCodeNotUsed(code, null);

        Role role = new Role()
                .setTenantId(tenantId)
                .setName(dto.getName().trim())
                .setCode(code)
                .setDescription(dto.getDescription());
        save(role);
        return role.getId();
    }

    @Override
    @Transactional
    public boolean updateRole(Long id, RoleFormDTO dto) {
        Role role = requireRole(id);
        String code = dto.getCode().trim();
        checkCodeNotUsed(code, id);

        role.setName(dto.getName().trim())
                .setCode(code)
                .setDescription(dto.getDescription());
        return updateById(role);
    }

    @Override
    @Transactional
    public boolean deleteRole(Long id) {
        Role role = requireRole(id);
        if (Objects.equals(role.getCode(), ROLE_CODE_MEMBER)) {
            throw new BizException("默认员工角色不能删除");
        }
        // 先删关联权限，避免残留无效的授权记录
        rolePermissionMapper.delete(new LambdaQueryWrapper<RolePermission>()
                .eq(RolePermission::getRoleId, id));
        return removeById(id);
    }

    @Override
    public PageDTO<RoleVO> pageRoles(PageQuery query) {
        PageQuery condition = query == null ? new PageQuery() : query;
        Page<Role> page = lambdaQuery()
                .orderByAsc(Role::getCreateTime)
                .page(new Page<>(condition.getPageNo(), condition.getPageSize()));

        List<RoleVO> list = new ArrayList<>();
        for (Role role : page.getRecords()) {
            RoleVO vo = new RoleVO();
            BeanUtils.copyProperties(role, vo);
            vo.setPermissionIds(permissionIds(role.getId()));
            list.add(vo);
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    /** 校验角色编码未被占用；修改时排除自身。 */
    private void checkCodeNotUsed(String code, Long excludeId) {
        var query = lambdaQuery().eq(Role::getCode, code);
        if (excludeId != null) {
            query.ne(Role::getId, excludeId);
        }
        if (query.count() > 0) {
            throw new BizException("角色编码已存在");
        }
    }

    private Role requireRole(Long id) {
        Role role = getById(id);
        if (role == null) {
            throw new BizException("角色不存在");
        }
        return role;
    }

    // ==================== 内置角色 ====================

    @Override
    @Transactional
    public Long getOrCreateDefault(Long tenantId) {
        return getOrCreateSystemRole(tenantId, ROLE_CODE_MEMBER, "员工", "默认员工角色", this::grantMemberPermissions);
    }

    @Override
    @Transactional
    public Long getOrCreateAdmin(Long tenantId) {
        return getOrCreateSystemRole(tenantId, ROLE_CODE_ADMIN, "企业管理员", "企业管理员角色", this::grantAllPermissions);
    }

    /**
     * 获取或创建内置角色，并补齐其权限。
     * 方法在目标企业的租户上下文中执行，结束后还原调用方的租户。
     */
    private Long getOrCreateSystemRole(Long tenantId, String code, String name, String description,
                                       PermissionGranter granter) {
        requireTenantId(tenantId);
        return runInTenant(tenantId, () -> {
            Role role = lambdaQuery().eq(Role::getCode, code).last("limit 1").one();
            if (role == null) {
                role = new Role().setTenantId(tenantId).setName(name).setCode(code).setDescription(description);
                save(role);
            }
            granter.grant(role.getId(), tenantId);
            return role.getId();
        });
    }

    /** 权限授予策略：接收角色 ID 与租户 ID，把对应权限写入角色。 */
    @FunctionalInterface
    private interface PermissionGranter {
        void grant(Long roleId, Long tenantId);
    }

    private void grantAllPermissions(Long roleId, Long tenantId) {
        grantPermissions(roleId, tenantId, permissionMapper.selectList(null));
    }

    private void grantMemberPermissions(Long roleId, Long tenantId) {
        grantPermissions(roleId, tenantId,
                permissionMapper.selectList(new LambdaQueryWrapper<Permission>()
                        .in(Permission::getPath, MEMBER_PATHS)));
    }

    /** 为角色补充尚未拥有的权限，已有的权限不重复写入。 */
    private void grantPermissions(Long roleId, Long tenantId, List<Permission> permissions) {
        if (permissions == null || permissions.isEmpty()) {
            return;
        }
        Set<Long> existing = new HashSet<>(permissionIds(roleId));
        for (Permission permission : permissions) {
            if (permission.getId() == null || existing.contains(permission.getId())) {
                continue;
            }
            rolePermissionMapper.insert(new RolePermission()
                    .setTenantId(tenantId)
                    .setRoleId(roleId)
                    .setPermissionId(permission.getId()));
        }
    }

    // ==================== 权限分配 ====================

    @Override
    public List<Long> permissionIds(Long roleId) {
        List<RolePermission> relations = rolePermissionMapper.selectList(
                new LambdaQueryWrapper<RolePermission>().eq(RolePermission::getRoleId, roleId));
        List<Long> permissionIds = new ArrayList<>();
        for (RolePermission relation : relations) {
            permissionIds.add(relation.getPermissionId());
        }
        return permissionIds;
    }

    /** 覆盖式分配权限：先清空原有授权，再按去重后的顺序重新写入。 */
    @Override
    @Transactional
    public boolean assignPermissions(Long roleId, List<Long> permissionIds) {
        Long tenantId = requireTenant();
        requireRole(roleId);

        rolePermissionMapper.delete(new LambdaQueryWrapper<RolePermission>()
                .eq(RolePermission::getRoleId, roleId));
        if (permissionIds != null) {
            Set<Long> uniqueIds = new LinkedHashSet<>(permissionIds);
            for (Long permissionId : uniqueIds) {
                if (permissionId == null) {
                    continue;
                }
                rolePermissionMapper.insert(new RolePermission()
                        .setTenantId(tenantId)
                        .setRoleId(roleId)
                        .setPermissionId(permissionId));
            }
        }
        return true;
    }

    // ==================== 工具方法 ====================

    /**
     * 在指定企业的租户上下文中执行任务，结束后还原调用方原来的租户。
     * 原本没有租户时，执行结束后清空租户上下文。
     */
    private <T> T runInTenant(Long tenantId, Supplier<T> task) {
        Long previousTenant = TenantContext.getTenant();
        boolean switched = !Objects.equals(previousTenant, tenantId);
        if (switched) {
            TenantContext.setTenant(tenantId);
        }
        try {
            return task.get();
        } finally {
            if (switched) {
                restoreTenant(previousTenant);
            }
        }
    }

    private void restoreTenant(Long previousTenant) {
        if (previousTenant == null) {
            TenantContext.removeTenant();
        } else {
            TenantContext.setTenant(previousTenant);
        }
    }

    private void requireTenantId(Long tenantId) {
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
    }

    private Long requireTenant() {
        Long tenantId = TenantContext.getTenant();
        requireTenantId(tenantId);
        return tenantId;
    }
}
