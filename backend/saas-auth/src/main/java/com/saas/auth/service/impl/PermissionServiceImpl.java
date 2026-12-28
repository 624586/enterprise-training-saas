package com.saas.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.client.MemberClient;
import com.saas.api.dto.stat.MemberSimpleDTO;
import com.saas.auth.domain.dto.PermissionFormDTO;
import com.saas.auth.domain.po.Permission;
import com.saas.auth.domain.po.RolePermission;
import com.saas.auth.domain.vo.PermissionVO;
import com.saas.auth.mapper.PermissionMapper;
import com.saas.auth.mapper.RolePermissionMapper;
import com.saas.auth.service.IPermissionService;
import com.saas.common.domain.R;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.AntPathMatcher;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Objects;

/**
 * 权限业务实现。
 * <p>权限是树形结构，每个叶子节点可以配置网关路径与 HTTP 方法。
 * 网关鉴权时调用 {@link #hasPermission}，判断用户所属角色是否拥有该路径的权限。</p>
 */
@Service
@RequiredArgsConstructor
public class PermissionServiceImpl extends ServiceImpl<PermissionMapper, Permission> implements IPermissionService {

    /** 顶层权限的父 ID */
    private static final long ROOT_PARENT_ID = 0L;
    /** 通配方法：匹配任意 HTTP 方法 */
    private static final String METHOD_ANY = "*";

    private final RolePermissionMapper rolePermissionMapper;
    private final MemberClient memberClient;

    // ==================== 增删改 ====================

    @Override
    @Transactional
    public Long createPermission(PermissionFormDTO dto) {
        Permission permission = new Permission()
                .setParentId(parentIdOrRoot(dto.getParentId()))
                .setName(dto.getName().trim())
                .setType(dto.getType())
                .setPath(dto.getPath())
                .setMethod(dto.getMethod())
                .setSort(sortOrDefault(dto.getSort()));
        save(permission);
        return permission.getId();
    }

    @Override
    @Transactional
    public boolean updatePermission(Long id, PermissionFormDTO dto) {
        Permission permission = getById(id);
        if (permission == null) {
            throw new BizException("权限不存在");
        }
        if (Objects.equals(id, dto.getParentId())) {
            throw new BizException("上级权限不能是自己");
        }
        permission.setParentId(parentIdOrRoot(dto.getParentId()))
                .setName(dto.getName().trim())
                .setType(dto.getType())
                .setPath(dto.getPath())
                .setMethod(dto.getMethod())
                .setSort(sortOrDefault(dto.getSort()));
        return updateById(permission);
    }

    @Override
    @Transactional
    public boolean deletePermission(Long id) {
        Permission permission = getById(id);
        if (permission == null) {
            throw new BizException("权限不存在");
        }
        long childCount = lambdaQuery().eq(Permission::getParentId, id).count();
        if (childCount > 0) {
            throw new BizException("存在下级权限，不能删除");
        }
        // 同时清理角色与该权限的关联
        rolePermissionMapper.delete(new LambdaQueryWrapper<RolePermission>()
                .eq(RolePermission::getPermissionId, id));
        return removeById(id);
    }

    // ==================== 查询 ====================

    @Override
    public List<PermissionVO> tree() {
        return buildTree(lambdaQuery().orderByAsc(Permission::getSort).list());
    }

    /**
     * 当前登录用户的权限树。
     * 没有租户、没有登录用户、或查不到成员角色时，返回空列表。
     */
    @Override
    public List<PermissionVO> currentPermissions() {
        Long tenantId = TenantContext.getTenant();
        Long userId = UserContext.getUser();
        if (tenantId == null || tenantId == 0 || userId == null) {
            return new ArrayList<>();
        }
        Long roleId = findRoleId(tenantId, userId);
        if (roleId == null) {
            return new ArrayList<>();
        }
        List<Long> permissionIds = permissionIdsOfRole(roleId);
        if (permissionIds.isEmpty()) {
            return new ArrayList<>();
        }
        return buildTree(listByIds(permissionIds));
    }

    /**
     * 网关鉴权：判断用户在指定企业中是否拥有访问 path + method 的权限。
     * <p>任一权限满足“路径匹配 且 方法匹配”即通过。路径支持精确相等或 Ant 通配（如 /cs/**）。</p>
     */
    @Override
    public boolean hasPermission(Long tenantId, Long userId, String path, String method) {
        if (tenantId == null || tenantId == 0 || userId == null || path == null || path.isEmpty()) {
            return false;
        }

        // 查询成员角色与权限时需要切换到目标企业的租户上下文
        Long previousTenant = TenantContext.getTenant();
        boolean switched = !Objects.equals(previousTenant, tenantId);
        if (switched) {
            TenantContext.setTenant(tenantId);
        }
        try {
            Long roleId = findRoleId(tenantId, userId);
            if (roleId == null) {
                return false;
            }
            List<Long> permissionIds = permissionIdsOfRole(roleId);
            if (permissionIds.isEmpty()) {
                return false;
            }
            return anyPermissionMatches(listByIds(permissionIds), path, method);
        } finally {
            if (switched) {
                restoreTenant(previousTenant);
            }
        }
    }

    /** 遍历权限，只要有一个同时满足路径和方法即返回 true。 */
    private boolean anyPermissionMatches(List<Permission> permissions, String path, String method) {
        AntPathMatcher matcher = new AntPathMatcher();
        for (Permission permission : permissions) {
            String permissionPath = permission.getPath();
            if (permissionPath == null || permissionPath.isEmpty()) {
                continue;
            }
            boolean pathMatched = matcher.match(permissionPath, path) || permissionPath.equals(path);
            if (pathMatched && isMethodMatched(permission.getMethod(), method)) {
                return true;
            }
        }
        return false;
    }

    /** 方法匹配：权限未配置方法、配置为 *、或与请求方法忽略大小写相等，均视为匹配。 */
    private boolean isMethodMatched(String permissionMethod, String requestMethod) {
        if (permissionMethod == null || permissionMethod.isEmpty() || METHOD_ANY.equals(permissionMethod)) {
            return true;
        }
        return permissionMethod.equalsIgnoreCase(requestMethod);
    }

    /** 查询成员在企业中的角色 ID；成员服务失败或成员没有角色时返回 null。 */
    private Long findRoleId(Long tenantId, Long userId) {
        R<MemberSimpleDTO> result = memberClient.getMember(tenantId, userId);
        if (result == null || result.getCode() != 200 || result.getData() == null) {
            return null;
        }
        return result.getData().getRoleId();
    }

    /** 查询角色拥有的权限 ID（去重）。 */
    private List<Long> permissionIdsOfRole(Long roleId) {
        List<RolePermission> relations = rolePermissionMapper.selectList(
                new LambdaQueryWrapper<RolePermission>().eq(RolePermission::getRoleId, roleId));
        // LinkedHashSet 去重并保持首次出现的顺序
        Set<Long> permissionIds = new LinkedHashSet<>();
        for (RolePermission relation : relations) {
            if (relation.getPermissionId() != null) {
                permissionIds.add(relation.getPermissionId());
            }
        }
        return new ArrayList<>(permissionIds);
    }

    // ==================== 工具方法 ====================

    /** 把权限树平铺列表转换为树形结构；父节点不存在时提升为顶层，避免丢失。 */
    private List<PermissionVO> buildTree(List<Permission> permissions) {
        Map<Long, PermissionVO> nodeById = new LinkedHashMap<>();
        for (Permission permission : permissions) {
            PermissionVO vo = new PermissionVO();
            BeanUtils.copyProperties(permission, vo);
            nodeById.put(permission.getId(), vo);
        }

        List<PermissionVO> roots = new ArrayList<>();
        for (PermissionVO node : nodeById.values()) {
            boolean isRoot = node.getParentId() == null
                    || node.getParentId() == ROOT_PARENT_ID
                    || !nodeById.containsKey(node.getParentId());
            if (isRoot) {
                roots.add(node);
            } else {
                nodeById.get(node.getParentId()).getChildren().add(node);
            }
        }
        return roots;
    }

    private Long parentIdOrRoot(Long parentId) {
        return parentId == null ? ROOT_PARENT_ID : parentId;
    }

    private int sortOrDefault(Integer sort) {
        return sort == null ? 0 : sort;
    }

    private void restoreTenant(Long previousTenant) {
        if (previousTenant == null) {
            TenantContext.removeTenant();
        } else {
            TenantContext.setTenant(previousTenant);
        }
    }
}
