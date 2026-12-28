package com.saas.trade.controller;

import com.saas.api.dto.trade.OrderPayInfoDTO;
import com.saas.api.dto.trade.PaymentCallbackDTO;
import com.saas.api.dto.trade.RefundCallbackDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.trade.domain.dto.OrderFormDTO;
import com.saas.trade.domain.vo.OrderVO;
import com.saas.trade.service.IOrderService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

/**
 * 订阅订单接口。
 */
@Api(tags = "订阅订单")
@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private final IOrderService orderService;

    @ApiOperation("创建订阅订单")
    @PostMapping
    public R<Long> create(@Valid @RequestBody OrderFormDTO dto) {
        return R.ok(orderService.createOrder(dto));
    }

    @ApiOperation("分页查询订单")
    @GetMapping("/page")
    public R<PageDTO<OrderVO>> page(PageQuery query) {
        return R.ok(orderService.pageOrders(query));
    }

    @ApiOperation("订单详情")
    @GetMapping("/{id}")
    public R<OrderVO> detail(@PathVariable("id") Long id) {
        return R.ok(orderService.detail(id));
    }

    @ApiOperation("取消订单")
    @PutMapping("/{id}/cancel")
    public R<Boolean> cancel(@PathVariable("id") Long id) {
        return R.ok(orderService.cancel(id));
    }

    @ApiOperation("订单支付信息（内部调用）")
    @GetMapping("/{id}/pay-info")
    public R<OrderPayInfoDTO> payInfo(@PathVariable("id") Long id) {
        return R.ok(orderService.payInfo(id));
    }

    @ApiOperation("退款完成回调（内部调用）")
    @PostMapping("/{id}/refund-callback")
    public R<Boolean> refundCallback(@PathVariable("id") Long id, @RequestBody RefundCallbackDTO dto) {
        dto.setOrderId(id);
        return R.ok(orderService.refundCallback(id, dto));
    }

    @ApiOperation("支付成功回调（内部调用）")
    @PostMapping("/{id}/pay-callback")
    public R<Boolean> payCallback(@PathVariable("id") Long id, @RequestBody PaymentCallbackDTO dto) {
        dto.setOrderId(id);
        return R.ok(orderService.payCallback(id, dto));
    }
}