package com.saas.api.client;

import com.saas.api.dto.trade.OrderPayInfoDTO;
import com.saas.api.dto.trade.PaymentCallbackDTO;
import com.saas.api.dto.trade.RefundCallbackDTO;
import com.saas.common.domain.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 交易服务 Feign 客户端，调用 saas-trade-service。
 * <p>支付服务通过本客户端查询订单并回调支付与退款结果。</p>
 */
@FeignClient(contextId = "trade", value = "saas-trade-service")
public interface TradeClient {

    /** 查询订单的支付信息。 */
    @GetMapping("/orders/{id}/pay-info")
    R<OrderPayInfoDTO> payInfo(@PathVariable("id") Long id);

    /** 支付成功回调：推进订单状态并激活订阅。 */
    @PostMapping("/orders/{id}/pay-callback")
    R<Boolean> payCallback(@PathVariable("id") Long id, @RequestBody PaymentCallbackDTO dto);

    /** 退款成功回调：推进订单状态并退还账单。 */
    @PostMapping("/orders/{id}/refund-callback")
    R<Boolean> refundCallback(@PathVariable("id") Long id, @RequestBody RefundCallbackDTO dto);
}
