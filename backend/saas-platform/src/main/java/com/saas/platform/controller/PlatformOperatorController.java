package com.saas.platform.controller;

import com.saas.api.client.UserClient;
import com.saas.api.dto.platform.PlatformUserDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.platform.service.PlatformAuditLogService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;

/**
 * 平台运营账号管理：查询平台账号、修改平台角色。
 */
@Api(tags = "平台运营账号")
@RestController
@RequestMapping("/operators")
@RequiredArgsConstructor
public class PlatformOperatorController {

    private final UserClient userClient;
    private final PlatformAuditLogService auditLogService;

    @ApiOperation("分页查询平台账号")
    @GetMapping("/page")
    public R<PageDTO<PlatformUserDTO>> page(PageQuery query,
                                            @RequestParam(value = "keyword", required = false) String keyword) {
        R<PageDTO<PlatformUserDTO>> result = userClient.platformUsers(query.getPageNo(), query.getPageSize(), keyword);
        if (result == null) {
            return R.ok(new PageDTO<>(0L, 0L, new ArrayList<>()));
        }
        return result;
    }

    @ApiOperation("修改平台角色")
    @PutMapping("/{userId}/role")
    public R<Boolean> updateRole(@PathVariable("userId") Long userId,
                                 @RequestParam("role") String role,
                                 @RequestHeader(value = "platform-role", required = false) String platformRole) {
        return auditLogService.execute("operator.role.update", "platform_operator", String.valueOf(userId), null,
                platformRole, "平台账号角色更新为 " + role, () -> userClient.updatePlatformRole(userId, role));
    }

    @ApiOperation("启用或禁用账号")
    @PutMapping("/{userId}/status")
    public R<Boolean> updateStatus(@PathVariable("userId") Long userId,
                                   @RequestParam("status") Integer status,
                                   @RequestHeader(value = "platform-role", required = false) String platformRole) {
        return auditLogService.execute("operator.status.update", "platform_operator", String.valueOf(userId), null,
                platformRole, "平台账号状态更新", () -> userClient.updateUserStatus(userId, status));
    }
}
