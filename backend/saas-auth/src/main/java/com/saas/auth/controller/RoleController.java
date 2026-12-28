package com.saas.auth.controller;

import com.saas.auth.domain.dto.RoleFormDTO;
import com.saas.auth.domain.dto.RolePermissionAssignDTO;
import com.saas.auth.domain.vo.RoleVO;
import com.saas.auth.service.IRoleService;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 角色管理接口：角色增删改查、角色权限分配，以及内置角色的内部获取接口。
 */
@Api(tags = "角色管理")
@RestController
@RequestMapping("/roles")
@RequiredArgsConstructor
public class RoleController {

    private final IRoleService roleService;

    @ApiOperation("创建角色")
    @PostMapping
    public R<Long> create(@Valid @RequestBody RoleFormDTO dto) {
        return R.ok(roleService.createRole(dto));
    }

    @ApiOperation("修改角色")
    @PutMapping("/{id}")
    public R<Boolean> update(@PathVariable("id") Long id, @Valid @RequestBody RoleFormDTO dto) {
        return R.ok(roleService.updateRole(id, dto));
    }

    @ApiOperation("删除角色")
    @DeleteMapping("/{id}")
    public R<Boolean> delete(@PathVariable("id") Long id) {
        return R.ok(roleService.deleteRole(id));
    }

    @ApiOperation("分页查询角色")
    @GetMapping("/page")
    public R<PageDTO<RoleVO>> page(PageQuery query) {
        return R.ok(roleService.pageRoles(query));
    }

    /** 内部接口：加入企业时获取默认员工角色，不存在则创建并补齐权限。 */
    @ApiOperation("获取或创建默认员工角色（内部调用）")
    @PostMapping("/default")
    public R<Long> defaultRole(@RequestParam("tenantId") Long tenantId) {
        return R.ok(roleService.getOrCreateDefault(tenantId));
    }

    /** 内部接口：创建企业时获取企业管理员角色，不存在则创建并授予全部权限。 */
    @ApiOperation("获取或创建企业管理员角色（内部调用）")
    @PostMapping("/admin")
    public R<Long> adminRole(@RequestParam("tenantId") Long tenantId) {
        return R.ok(roleService.getOrCreateAdmin(tenantId));
    }

    @ApiOperation("查询角色权限 id")
    @GetMapping("/{id}/permissions")
    public R<List<Long>> permissions(@PathVariable("id") Long id) {
        return R.ok(roleService.permissionIds(id));
    }

    /** 覆盖式分配：提交的权限 ID 列表即为角色的全部权限。 */
    @ApiOperation("分配角色权限")
    @PutMapping("/{id}/permissions")
    public R<Boolean> assignPermissions(@PathVariable("id") Long id,
                                        @RequestBody RolePermissionAssignDTO dto) {
        return R.ok(roleService.assignPermissions(id, dto.getPermissionIds()));
    }
}
