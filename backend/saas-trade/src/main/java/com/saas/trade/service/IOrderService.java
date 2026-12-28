package com.saas.trade.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.api.dto.trade.OrderPayInfoDTO;
import com.saas.api.dto.trade.PaymentCallbackDTO;
import com.saas.api.dto.trade.RefundCallbackDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.trade.domain.dto.OrderFormDTO;
import com.saas.trade.domain.po.Order;
import com.saas.trade.domain.vo.OrderVO;

/**
 * 订阅订单业务接口。
 */
public interface IOrderService extends IService<Order> {

    Long createOrder(OrderFormDTO dto);

    OrderPayInfoDTO payInfo(Long orderId);

    boolean payCallback(Long orderId, PaymentCallbackDTO dto);

    boolean refundCallback(Long orderId, RefundCallbackDTO dto);

    OrderVO detail(Long orderId);

    PageDTO<OrderVO> pageOrders(PageQuery query);

    boolean cancel(Long orderId);
}