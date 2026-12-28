package com.saas.tenant.controller;

import com.saas.api.dto.invoice.InvoiceApplicationCreateDTO;
import com.saas.api.dto.invoice.InvoiceApplicationProcessDTO;
import com.saas.api.dto.invoice.InvoiceApplicationVO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.tenant.service.IInvoiceApplicationService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 企业账单发票申请和平台内部处理接口。 */
@Api(tags = "发票申请")
@RestController
@RequestMapping("/subscriptions")
@RequiredArgsConstructor
public class InvoiceApplicationController {

    private final IInvoiceApplicationService invoiceService;

    @ApiOperation("申请已支付账单的发票")
    @PostMapping("/invoices")
    public R<InvoiceApplicationVO> apply(@RequestBody InvoiceApplicationCreateDTO dto) {
        return R.ok(invoiceService.apply(dto));
    }

    @ApiOperation("分页查询本企业发票申请")
    @GetMapping("/invoices/page")
    public R<PageDTO<InvoiceApplicationVO>> tenantPage(PageQuery query) {
        return R.ok(invoiceService.tenantPage(query));
    }

    /** 以下接口仅供平台运营服务直连调用，网关拒绝外部访问 /internal/ 路径。 */
    @ApiOperation("平台跨企业查询发票申请（内部调用）")
    @GetMapping("/internal/invoices/page")
    public R<PageDTO<InvoiceApplicationVO>> platformPage(
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestParam(value = "status", required = false) Integer status,
            PageQuery query) {
        return R.ok(invoiceService.platformPage(tenantId, status, query));
    }

    @ApiOperation("平台登记发票号码和下载链接（内部调用）")
    @PostMapping("/internal/invoices/{id}/issue")
    public R<Boolean> issue(@PathVariable("id") Long id,
                            @RequestParam("tenantId") Long tenantId,
                            @RequestParam("handledBy") Long handledBy,
                            @RequestBody InvoiceApplicationProcessDTO dto) {
        return R.ok(invoiceService.issue(id, tenantId, handledBy, dto));
    }

    @ApiOperation("平台驳回发票申请（内部调用）")
    @PostMapping("/internal/invoices/{id}/reject")
    public R<Boolean> reject(@PathVariable("id") Long id,
                             @RequestParam("tenantId") Long tenantId,
                             @RequestParam("handledBy") Long handledBy,
                             @RequestBody InvoiceApplicationProcessDTO dto) {
        return R.ok(invoiceService.reject(id, tenantId, handledBy, dto));
    }
}
