package com.saas.pay.domain.dto;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 预支付参数。
 */
@Data
@ApiModel("预支付参数")
public class PrepayDTO {

    @NotNull(message = "订单不能为空")
    private Long orderId;

    private String channel = "mock";
}