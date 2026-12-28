package com.saas.auth.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.auth.domain.dto.PermissionFormDTO;
import com.saas.auth.domain.po.Permission;
import com.saas.auth.domain.vo.PermissionVO;

import java.util.List;

/**
 * 权限业务接口。
 */
public interface IPermissionService extends IService<Permission> {

    Long createPermission(PermissionFormDTO dto);

    boolean updatePermission(Long id, PermissionFormDTO dto);

    boolean deletePermission(Long id);

    List<PermissionVO> tree();

    List<PermissionVO> currentPermissions();

    /** 校验用户是否拥有指定请求权限 */
    boolean hasPermission(Long tenantId, Long userId, String path, String method);
}