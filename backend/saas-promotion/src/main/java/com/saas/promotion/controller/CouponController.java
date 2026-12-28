package com.saas.promotion.controller;

import com.saas.api.dto.promotion.CouponApplyDTO;
import com.saas.api.dto.promotion.CouponApplyResultDTO;
import com.saas.api.dto.promotion.CouponReleaseDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.promotion.domain.dto.CouponFormDTO;
import com.saas.promotion.domain.dto.IssueCouponDTO;
import com.saas.promotion.domain.vo.CouponVO;
import com.saas.promotion.domain.vo.UserCouponVO;
import com.saas.promotion.service.ICouponService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 优惠券接口：模板管理、发放、用户查询，以及交易服务调用的核销与释放。
 */
@Api(tags = "优惠券")
@RestController
@RequestMapping("/coupons")
@RequiredArgsConstructor
public class CouponController {

    private final ICouponService couponService;

    @ApiOperation("创建优惠券")
    @PostMapping
    public R<Long> create(@Valid @RequestBody CouponFormDTO dto) {
        return R.ok(couponService.createCoupon(dto));
    }

    @ApiOperation("分页查询优惠券")
    @GetMapping("/page")
    public R<PageDTO<CouponVO>> page(PageQuery query) {
        return R.ok(couponService.pageCoupons(query));
    }

    @ApiOperation("发放优惠券")
    @PostMapping("/{id}/issue")
    public R<Integer> issue(@PathVariable("id") Long id, @Valid @RequestBody IssueCouponDTO dto) {
        return R.ok(couponService.issue(id, dto));
    }

    @ApiOperation("我的优惠券")
    @GetMapping("/my")
    public R<List<UserCouponVO>> myCoupons() {
        return R.ok(couponService.myCoupons());
    }

    @ApiOperation("企业订阅券")
    @GetMapping("/tenant")
    public R<List<UserCouponVO>> tenantCoupons() {
        couponService.syncPointsRewardForCurrentTenant();
        return R.ok(couponService.tenantCoupons());
    }

    /** 内部接口：下单时由交易服务调用，核销用户的一张优惠券并返回优惠金额。 */
    @ApiOperation("核销优惠券（内部调用）")
    @PostMapping("/apply")
    public R<CouponApplyResultDTO> apply(@RequestBody CouponApplyDTO dto) {
        return R.ok(couponService.apply(dto));
    }

    /** 内部接口：订单取消或退款时由交易服务调用，释放优惠券。 */
    @ApiOperation("释放优惠券（内部调用）")
    @PostMapping("/release")
    public R<Boolean> release(@RequestBody CouponReleaseDTO dto) {
        return R.ok(couponService.release(dto));
    }
}
