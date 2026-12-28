package com.saas.platform.controller;

import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.platform.domain.po.PlatformAuditLog;
import com.saas.platform.service.PlatformAuditLogService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 平台超级管理员查询关键操作审计记录。 */
@Api(tags = "平台操作审计")
@RestController
@RequestMapping("/audit-logs")
@RequiredArgsConstructor
public class PlatformAuditLogController {

    private final PlatformAuditLogService auditLogService;

    @ApiOperation("平台操作审计分页")
    @GetMapping("/page")
    public R<PageDTO<PlatformAuditLog>> page(
            PageQuery query,
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestParam(value = "operatorId", required = false) Long operatorId,
            @RequestParam(value = "action", required = false) String action,
            @RequestParam(value = "resourceId", required = false) String resourceId,
            @RequestHeader(value = "platform-role", required = false) String platformRole) {
        if (!"PLATFORM_ADMIN".equals(platformRole)) {
            throw new BizException(403, "只有平台超级管理员可以查看操作审计");
        }
        return R.ok(auditLogService.page(query, tenantId, operatorId, action, resourceId));
    }
}
