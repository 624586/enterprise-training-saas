package com.saas.tenant.controller;

import com.saas.api.dto.plan.ActivateAndBillDTO;
import com.saas.api.dto.plan.ActivateSubscriptionDTO;
import com.saas.api.dto.plan.RefundBillDTO;
import com.saas.api.dto.plan.SeatPricingDTO;
import com.saas.api.dto.plan.SeatUsageDTO;
import com.saas.api.dto.plan.SubscriptionDTO;
import com.saas.tenant.domain.dto.SeatReductionDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.tenant.domain.po.Bill;
import com.saas.tenant.service.ISubscriptionService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 企业订阅接口：查询当前订阅、激活/续费/升级、账单查询与退款。
 * <p>激活与退款等写操作主要由支付服务通过内部调用触发。</p>
 */
@Api(tags = "企业订阅")
@RestController
@RequestMapping("/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final ISubscriptionService subscriptionService;

    @ApiOperation("席位计价规则")
    @GetMapping("/seat-pricing")
    public R<SeatPricingDTO> seatPricing() {
        return R.ok(subscriptionService.seatPricing());
    }

    @ApiOperation("企业席位用量")
    @GetMapping("/seat-usage")
    public R<SeatUsageDTO> seatUsage(@RequestParam("tenantId") Long tenantId) {
        return R.ok(subscriptionService.seatUsage(tenantId));
    }

    @ApiOperation("安排订阅到期时减少席位")
    @PostMapping("/seat-reduction")
    public R<SubscriptionDTO> scheduleSeatReduction(@RequestBody SeatReductionDTO dto) {
        return R.ok(subscriptionService.scheduleSeatReduction(dto.getSeats()));
    }

    @GetMapping("/current")
    public R<SubscriptionDTO> current(@RequestParam("tenantId") Long tenantId) {
        return R.ok(subscriptionService.current(tenantId));
    }

    @ApiOperation("分页查询企业账单")
    @GetMapping("/bills/page")
    public R<PageDTO<Bill>> bills(@RequestParam("tenantId") Long tenantId, PageQuery query) {
        return R.ok(subscriptionService.pageBills(tenantId, query));
    }

    @ApiOperation("订单账单退款（内部调用）")
    @PostMapping("/bills/refund")
    public R<Boolean> refundBill(@RequestBody RefundBillDTO dto) {
        return R.ok(subscriptionService.refundBill(dto));
    }

    @ApiOperation("取消当前订阅（内部调用）")
    @PostMapping("/cancel-current")
    public R<Boolean> cancelCurrent(@RequestParam("tenantId") Long tenantId) {
        return R.ok(subscriptionService.cancelCurrent(tenantId));
    }

    @ApiOperation("激活订阅并生成账单（内部调用）")
    @PostMapping("/activate-and-bill")
    public R<SubscriptionDTO> activateAndBill(@RequestBody ActivateAndBillDTO dto) {
        return R.ok(subscriptionService.activateAndBill(dto));
    }

    @ApiOperation("激活/续费/升级订阅")
    @PostMapping("/activate")
    public R<SubscriptionDTO> activate(@RequestBody ActivateSubscriptionDTO dto) {
        return R.ok(subscriptionService.activate(dto));
    }
}
