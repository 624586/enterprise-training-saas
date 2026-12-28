package com.saas.platform.controller;

import com.saas.api.client.SubscriptionClient;
import com.saas.api.dto.invoice.InvoiceApplicationProcessDTO;
import com.saas.api.dto.invoice.InvoiceApplicationVO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.UserContext;
import com.saas.platform.service.PlatformAuditLogService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 平台管理员处理企业发票申请。 */
@Api(tags = "平台发票管理")
@RestController
@RequestMapping("/invoices")
@RequiredArgsConstructor
public class PlatformInvoiceController {

    private static final String PLATFORM_ROLE_ADMIN = "PLATFORM_ADMIN";

    private final SubscriptionClient subscriptionClient;
    private final PlatformAuditLogService auditLogService;

    @ApiOperation("跨企业分页查询发票申请")
    @GetMapping("/page")
    public R<PageDTO<InvoiceApplicationVO>> page(
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestParam(value = "status", required = false) Integer status,
            PageQuery query,
            @RequestHeader(value = "platform-role", required = false) String platformRole) {
        requirePlatformAdmin(platformRole);
        return subscriptionClient.platformInvoicePage(tenantId, status,
                query.getPageNo(), query.getPageSize());
    }

    @ApiOperation("登记发票号码和下载链接")
    @PostMapping("/{id}/issue")
    public R<Boolean> issue(@PathVariable("id") Long id,
                            @RequestParam("tenantId") Long tenantId,
                            @RequestBody InvoiceApplicationProcessDTO dto,
                            @RequestHeader(value = "platform-role", required = false) String platformRole) {
        requirePlatformAdmin(platformRole);
        Long handledBy = UserContext.getUser();
        if (handledBy == null) {
            throw new BizException(401, "请先登录");
        }
        return auditLogService.execute("invoice.issue", "invoice_application", String.valueOf(id), tenantId,
                platformRole, "登记发票信息", () -> subscriptionClient.issueInvoice(id, tenantId, handledBy, dto));
    }

    @ApiOperation("驳回发票申请")
    @PostMapping("/{id}/reject")
    public R<Boolean> reject(@PathVariable("id") Long id,
                             @RequestParam("tenantId") Long tenantId,
                             @RequestBody InvoiceApplicationProcessDTO dto,
                             @RequestHeader(value = "platform-role", required = false) String platformRole) {
        requirePlatformAdmin(platformRole);
        Long handledBy = UserContext.getUser();
        if (handledBy == null) {
            throw new BizException(401, "请先登录");
        }
        return auditLogService.execute("invoice.reject", "invoice_application", String.valueOf(id), tenantId,
                platformRole, "发票申请被驳回", () -> subscriptionClient.rejectInvoice(id, tenantId, handledBy, dto));
    }

    private void requirePlatformAdmin(String platformRole) {
        if (!PLATFORM_ROLE_ADMIN.equals(platformRole)) {
            throw new BizException(403, "只有平台超级管理员可以处理发票申请");
        }
    }
}
