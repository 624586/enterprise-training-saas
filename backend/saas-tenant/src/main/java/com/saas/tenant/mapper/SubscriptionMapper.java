package com.saas.tenant.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.saas.tenant.domain.po.Subscription;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * 订阅 Mapper。
 */
public interface SubscriptionMapper extends BaseMapper<Subscription> {

    /**
     * 定时任务跨企业将到期订阅转为到期状态。
     * 该方法显式忽略租户拦截器，SQL 保留软删除和生效状态条件。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE subscription " +
            "SET status = #{expiredStatus}, update_time = #{now} " +
            "WHERE end_time < #{now} AND status = #{activeStatus} AND deleted = 0")
    int expireOverdueSubscriptions(@Param("now") LocalDateTime now,
                                  @Param("activeStatus") int activeStatus,
                                  @Param("expiredStatus") int expiredStatus);
}
