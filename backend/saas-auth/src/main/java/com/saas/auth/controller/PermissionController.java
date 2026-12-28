package com.saas.auth.controller;

import com.saas.auth.domain.dto.PermissionFormDTO;
import com.saas.auth.domain.vo.PermissionVO;
import com.saas.auth.service.IPermissionService;
import com.saas.common.domain.R;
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
 * 权限管理接口：权限的增删改、权限树，以及网关使用的鉴权与当前用户权限查询。
 */
@Api(tags = "权限管理")
@RestController
@RequestMapping("/permissions")
@RequiredArgsConstructor
public class PermissionController {

    private final IPermissionService permissionService;

    @ApiOperation("创建权限")
    @PostMapping
    public R<Long> create(@Valid @RequestBody PermissionFormDTO dto) {
        return R.ok(permissionService.createPermission(dto));
    }

    @ApiOperation("修改权限")
    @PutMapping("/{id}")
    public R<Boolean> update(@PathVariable("id") Long id, @Valid @RequestBody PermissionFormDTO dto) {
        return R.ok(permissionService.updatePermission(id, dto));
    }

    @ApiOperation("删除权限")
    @DeleteMapping("/{id}")
    public R<Boolean> delete(@PathVariable("id") Long id) {
        return R.ok(permissionService.deletePermission(id));
    }

    @ApiOperation("权限树")
    @GetMapping("/tree")
    public R<List<PermissionVO>> tree() {
        return R.ok(permissionService.tree());
    }

    /** 网关调用：判断用户在指定企业中是否可以访问 path + method。 */
    @ApiOperation("校验权限（内部调用）")
    @GetMapping("/check")
    public R<Boolean> check(@RequestParam("tenantId") Long tenantId,
                            @RequestParam("userId") Long userId,
                            @RequestParam("path") String path,
                            @RequestParam("method") String method) {
        return R.ok(permissionService.hasPermission(tenantId, userId, path, method));
    }

    @ApiOperation("当前用户权限树")
    @GetMapping("/current")
    public R<List<PermissionVO>> current() {
        return R.ok(permissionService.currentPermissions());
    }
}
