package com.saas.promotion.controller;

import com.saas.api.dto.promotion.PointsRewardIssueDTO;
import com.saas.common.domain.R;
import com.saas.promotion.service.ICouponService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 学习服务调用的积分奖励券内部接口。 */
@Api(tags = "积分奖励券内部接口")
@RestController
@RequestMapping("/internal/coupons")
@RequiredArgsConstructor
public class InternalPointsCouponController {

    private final ICouponService couponService;

    @ApiOperation("按企业积分档位幂等发放订阅券")
    @PostMapping("/points-rewards")
    public R<Integer> issuePointsRewards(@RequestBody PointsRewardIssueDTO dto) {
        return R.ok(couponService.issuePointsRewards(dto));
    }
}
