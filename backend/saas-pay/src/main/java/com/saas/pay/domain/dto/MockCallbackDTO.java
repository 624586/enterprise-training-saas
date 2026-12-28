package com.saas.pay.domain.dto;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 模拟支付回调参数。
 */
@Data
@ApiModel("模拟支付回调参数")
public class MockCallbackDTO {

    @NotBlank(message = "交易号不能为空")
    private String tradeNo;
}