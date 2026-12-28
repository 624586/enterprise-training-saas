package com.saas.promotion.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.saas.promotion.domain.po.PointsCouponReward;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;

/** 企业积分订阅券档位领取记录 Mapper。 */
public interface PointsCouponRewardMapper extends BaseMapper<PointsCouponReward> {

    /** 通过唯一键原子占用档位；已领取时返回 0。 */
    @InterceptorIgnore(tenantLine = "true")
    @Insert("INSERT IGNORE INTO points_coupon_reward "
            + "(id, tenant_id, points_threshold, coupon_id, user_coupon_id, create_time) "
            + "VALUES (#{id}, #{tenantId}, #{pointsThreshold}, #{couponId}, #{userCouponId}, NOW())")
    int insertIfAbsent(@Param("id") Long id,
                       @Param("tenantId") Long tenantId,
                       @Param("pointsThreshold") Integer pointsThreshold,
                       @Param("couponId") Long couponId,
                       @Param("userCouponId") Long userCouponId);
}
