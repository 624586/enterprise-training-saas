package com.saas.api.client;

import com.saas.api.dto.promotion.CouponApplyDTO;
import com.saas.api.dto.promotion.CouponApplyResultDTO;
import com.saas.api.dto.promotion.CouponReleaseDTO;
import com.saas.api.dto.promotion.PointsRewardIssueDTO;
import com.saas.common.domain.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 营销服务 Feign 客户端，调用 saas-promotion-service。
 */
@FeignClient(contextId = "promotion", value = "saas-promotion-service")
public interface PromotionClient {

    /** 下单时核销优惠券并返回优惠金额。 */
    @PostMapping("/coupons/apply")
    R<CouponApplyResultDTO> apply(@RequestBody CouponApplyDTO dto);

    /** 取消订单或退款时释放优惠券。 */
    @PostMapping("/coupons/release")
    R<Boolean> release(@RequestBody CouponReleaseDTO dto);

    /** 按企业累计学习积分幂等发放订阅奖励券，仅供学习服务调用。 */
    @PostMapping("/internal/coupons/points-rewards")
    R<Integer> issuePointsRewards(@RequestBody PointsRewardIssueDTO dto);
}
