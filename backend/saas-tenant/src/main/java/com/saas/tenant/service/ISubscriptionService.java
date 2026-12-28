package com.saas.tenant.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.api.dto.plan.ActivateAndBillDTO;
import com.saas.api.dto.plan.ActivateSubscriptionDTO;
import com.saas.api.dto.plan.SeatPricingDTO;
import com.saas.api.dto.plan.SeatUsageDTO;
import com.saas.api.dto.plan.SubscriptionDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.tenant.domain.po.Bill;
import com.saas.tenant.domain.po.Subscription;

/**
 * 企业订阅业务接口。
 */
public interface ISubscriptionService extends IService<Subscription> {

    SubscriptionDTO activate(ActivateSubscriptionDTO dto);

    SubscriptionDTO activateAndBill(ActivateAndBillDTO dto);

    boolean refundBill(com.saas.api.dto.plan.RefundBillDTO dto);

    SubscriptionDTO scheduleSeatReduction(Integer seats);

    PageDTO<Bill> pageBills(Long tenantId, PageQuery query);

    SubscriptionDTO current(Long tenantId);

    /** 企业席位用量：已购、已用与剩余。 */
    SeatUsageDTO seatUsage(Long tenantId);

    /** 按席位计价规则：单价与允许的席位区间。 */
    SeatPricingDTO seatPricing();

    boolean cancelCurrent(Long tenantId);
}
