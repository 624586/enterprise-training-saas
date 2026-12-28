package com.saas.trade.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.saas.trade.domain.po.Order;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 订单 Mapper。
 */
public interface OrderMapper extends BaseMapper<Order> {

    /** 支付服务回调时按订单 id 查询（忽略租户上下文） */
    @InterceptorIgnore(tenantLine = "true")
    @Select("select * from `order` where id = #{id} and deleted = 0 limit 1")
    Order selectByIdIgnoreTenant(@Param("id") Long id);
}