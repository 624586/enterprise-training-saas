package com.saas.trade.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;

/**
 * 创建订阅订单参数。
 */
@Data
@ApiModel("创建订阅订单参数")
public class OrderFormDTO {

    @ApiModelProperty("套餐 id：按席位计价时可留空，服务端使用默认套餐")
    private Long planId;

    @ApiModelProperty(value = "购买席位数", required = true)
    @NotNull(message = "席位数不能为空")
    @Min(value = 1, message = "席位数至少为1")
    private Integer seats;

    @ApiModelProperty("购买月数，默认使用套餐月数")
    @Min(value = 1, message = "购买月数至少为1")
    private Integer months;

    @ApiModelProperty("用户优惠券 id")
    private Long userCouponId;
}