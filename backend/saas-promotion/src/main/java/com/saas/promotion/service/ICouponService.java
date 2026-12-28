package com.saas.promotion.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.api.dto.promotion.CouponApplyDTO;
import com.saas.api.dto.promotion.CouponApplyResultDTO;
import com.saas.api.dto.promotion.CouponReleaseDTO;
import com.saas.api.dto.promotion.PointsRewardIssueDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.promotion.domain.dto.CouponFormDTO;
import com.saas.promotion.domain.dto.IssueCouponDTO;
import com.saas.promotion.domain.po.Coupon;
import com.saas.promotion.domain.vo.CouponVO;
import com.saas.promotion.domain.vo.UserCouponVO;

import java.util.List;

/**
 * 优惠券业务接口。
 */
public interface ICouponService extends IService<Coupon> {

    Long createCoupon(CouponFormDTO dto);

    PageDTO<CouponVO> pageCoupons(PageQuery query);

    int issue(Long couponId, IssueCouponDTO dto);

    List<UserCouponVO> myCoupons();

    List<UserCouponVO> tenantCoupons();

    void syncPointsRewardForCurrentTenant();

    int issuePointsRewards(PointsRewardIssueDTO dto);

    CouponApplyResultDTO apply(CouponApplyDTO dto);

    boolean release(CouponReleaseDTO dto);
}
