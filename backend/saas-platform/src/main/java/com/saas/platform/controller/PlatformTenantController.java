package com.saas.platform.controller;

import com.saas.api.client.TenantClient;
import com.saas.api.client.UserClient;
import com.saas.api.client.PointsClient;
import com.saas.api.dto.learning.TenantPointsSummaryDTO;
import com.saas.api.dto.tenant.TenantBrandingDTO;
import com.saas.api.dto.tenant.TenantSimpleDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.platform.service.PlatformAuditLogService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 平台企业运营接口：查询所有企业、为指定用户建企、启用或停用企业。
 */
@Api(tags = "平台企业运营")
@RestController
@RequestMapping("/tenants")
@RequiredArgsConstructor
public class PlatformTenantController {

    private final TenantClient tenantClient;
    private final UserClient userClient;
    private final PointsClient pointsClient;
    private final PlatformAuditLogService auditLogService;

    private static final String PLATFORM_ROLE_ADMIN = "PLATFORM_ADMIN";

    @ApiOperation("平台企业分页")
    @GetMapping("/page")
    public R<PageDTO<TenantSimpleDTO>> page(PageQuery query,
                                            @RequestParam(value = "keyword", required = false) String keyword,
                                            @RequestParam(value = "status", required = false) Integer status) {
        return tenantClient.platformTenantPage(query.getPageNo(), query.getPageSize(), keyword, status);
    }

    /** 平台管理员查询当前企业页的积分汇总；该接口由网关限制为平台管理员。 */
    @ApiOperation("平台企业积分汇总")
    @GetMapping("/points")
    public R<List<TenantPointsSummaryDTO>> points(@RequestParam("tenantIds") List<Long> tenantIds) {
        return pointsClient.tenantTotals(tenantIds);
    }

    /**
     * 平台为指定用户建企并绑定为企业管理员。
     * 用于平台直接开通企业，以及测试环境替代已关闭的自助建企通道。
     */
    @ApiOperation("平台为指定用户建企")
    @PostMapping("/create-for-user")
    public R<Long> createForUser(@RequestParam("userId") Long userId,
                                 @RequestParam("name") String name,
                                 @RequestParam("code") String code,
                                 @RequestParam(value = "contactName", required = false) String contactName,
                                 @RequestParam(value = "contactPhone", required = false) String contactPhone,
                                 @RequestHeader(value = "platform-role", required = false) String platformRole) {
        return auditLogService.execute("tenant.create_for_user", "user", String.valueOf(userId), null,
                platformRole, "平台为用户开通企业", () ->
                        userClient.createTenantForUser(userId, name, code, contactName, contactPhone));
    }

    @ApiOperation("平台设置企业状态")
    @PutMapping("/{id}/status")
    public R<Boolean> updateStatus(@PathVariable("id") Long id,
                                   @RequestParam("status") Integer status,
                                   @RequestHeader(value = "platform-role", required = false) String platformRole) {
        return auditLogService.execute("tenant.status.update", "tenant", String.valueOf(id), id,
                platformRole, "企业状态更新", () -> tenantClient.updateTenantStatus(id, status));
    }

    @ApiOperation("平台设置企业品牌资料")
    @PutMapping("/{id}/branding")
    public R<Boolean> updateBranding(@PathVariable("id") Long id,
                                     @RequestBody TenantBrandingDTO dto,
                                     @RequestHeader(value = "platform-role", required = false) String platformRole) {
        if (!PLATFORM_ROLE_ADMIN.equals(platformRole)) {
            throw new com.saas.common.exception.BizException(403, "只有平台超级管理员可以修改企业品牌资料");
        }
        return auditLogService.execute("tenant.branding.update", "tenant", String.valueOf(id), id,
                platformRole, "企业品牌资料更新", () -> tenantClient.updateTenantBranding(id, dto));
    }
}
