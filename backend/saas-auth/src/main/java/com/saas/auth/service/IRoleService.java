package com.saas.auth.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.auth.domain.dto.RoleFormDTO;
import com.saas.auth.domain.po.Role;
import com.saas.auth.domain.vo.RoleVO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;

import java.util.List;

/**
 * 角色业务接口。
 */
public interface IRoleService extends IService<Role> {

    Long createRole(RoleFormDTO dto);

    boolean updateRole(Long id, RoleFormDTO dto);

    boolean deleteRole(Long id);

    PageDTO<RoleVO> pageRoles(PageQuery query);

    Long getOrCreateDefault(Long tenantId);

    Long getOrCreateAdmin(Long tenantId);

    List<Long> permissionIds(Long roleId);

    boolean assignPermissions(Long roleId, List<Long> permissionIds);
}