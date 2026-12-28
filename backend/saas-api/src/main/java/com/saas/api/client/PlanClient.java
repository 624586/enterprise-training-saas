package com.saas.api.client;

import com.saas.api.dto.plan.PlanDTO;
import com.saas.api.dto.plan.SeatPricingDTO;
import com.saas.common.domain.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 套餐 Feign 客户端，调用 saas-tenant-service。
 */
@FeignClient(contextId = "plan", value = "saas-tenant-service")
public interface PlanClient {

    /** 查询套餐详情，下单时使用。 */
    @GetMapping("/plans/{id}")
    R<PlanDTO> getPlan(@PathVariable("id") Long id);

    /** 默认套餐：按席位计价时内部使用。 */
    @GetMapping("/plans/internal/default")
    R<Long> defaultPlanId();

    /** 席位计价规则：每人每年单价与席位区间。 */
    @GetMapping("/subscriptions/seat-pricing")
    R<SeatPricingDTO> seatPricing();
}
