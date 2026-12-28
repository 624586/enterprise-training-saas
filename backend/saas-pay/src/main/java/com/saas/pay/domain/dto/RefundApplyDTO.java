package com.saas.pay.domain.dto;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * 退款申请参数。
 */
@Data
@ApiModel("退款申请参数")
public class RefundApplyDTO {

    @NotNull(message = "订单不能为空")
    private Long orderId;

    @NotNull(message = "退款金额不能为空")
    @DecimalMin(value = "0.01", message = "退款金额必须大于0")
    private BigDecimal amount;

    private String reason;
}