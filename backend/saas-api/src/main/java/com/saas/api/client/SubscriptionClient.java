package com.saas.api.client;

import com.saas.api.dto.plan.ActivateAndBillDTO;
import com.saas.api.dto.plan.ActivateSubscriptionDTO;
import com.saas.api.dto.plan.RefundBillDTO;
import com.saas.api.dto.plan.SubscriptionDTO;
import com.saas.api.dto.invoice.InvoiceApplicationCreateDTO;
import com.saas.api.dto.invoice.InvoiceApplicationProcessDTO;
import com.saas.api.dto.invoice.InvoiceApplicationVO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 订阅 Feign 客户端，调用 saas-tenant-service。
 */
@FeignClient(contextId = "subscription", value = "saas-tenant-service")
public interface SubscriptionClient {

    /** 激活、续费或升级订阅。 */
    @PostMapping("/subscriptions/activate")
    R<SubscriptionDTO> activate(@RequestBody ActivateSubscriptionDTO dto);

    /** 激活订阅并生成账单，由交易服务在支付成功后调用。 */
    @PostMapping("/subscriptions/activate-and-bill")
    R<SubscriptionDTO> activateAndBill(@RequestBody ActivateAndBillDTO dto);

    /** 将订单对应的账单标记为已退款。 */
    @PostMapping("/subscriptions/bills/refund")
    R<Boolean> refundBill(@RequestBody RefundBillDTO dto);

    /** 企业申请账单发票。 */
    @PostMapping("/subscriptions/invoices")
    R<InvoiceApplicationVO> applyInvoice(@RequestBody InvoiceApplicationCreateDTO dto);

    /** 企业查询本企业发票申请。 */
    @GetMapping("/subscriptions/invoices/page")
    R<PageDTO<InvoiceApplicationVO>> invoicePage(@RequestParam("pageNo") Integer pageNo,
                                                  @RequestParam("pageSize") Integer pageSize);

    /** 平台管理员跨企业查询发票申请，直接服务调用。 */
    @GetMapping("/subscriptions/internal/invoices/page")
    R<PageDTO<InvoiceApplicationVO>> platformInvoicePage(@RequestParam(value = "tenantId", required = false) Long tenantId,
                                                          @RequestParam(value = "status", required = false) Integer status,
                                                          @RequestParam("pageNo") Integer pageNo,
                                                          @RequestParam("pageSize") Integer pageSize);

    /** 平台管理员登记发票信息，直接服务调用。 */
    @PostMapping("/subscriptions/internal/invoices/{id}/issue")
    R<Boolean> issueInvoice(@PathVariable("id") Long id,
                            @RequestParam("tenantId") Long tenantId,
                            @RequestParam("handledBy") Long handledBy,
                            @RequestBody InvoiceApplicationProcessDTO dto);

    /** 平台管理员驳回发票申请，直接服务调用。 */
    @PostMapping("/subscriptions/internal/invoices/{id}/reject")
    R<Boolean> rejectInvoice(@PathVariable("id") Long id,
                             @RequestParam("tenantId") Long tenantId,
                             @RequestParam("handledBy") Long handledBy,
                             @RequestBody InvoiceApplicationProcessDTO dto);

    /** 查询企业当前生效的订阅。 */
    @GetMapping("/subscriptions/current")
    R<SubscriptionDTO> current(@RequestParam("tenantId") Long tenantId);

    /** 取消企业当前订阅，退款时调用。 */
    @PostMapping("/subscriptions/cancel-current")
    R<Boolean> cancelCurrent(@RequestParam("tenantId") Long tenantId);
}
