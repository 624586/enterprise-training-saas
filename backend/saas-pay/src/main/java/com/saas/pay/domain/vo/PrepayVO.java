package com.saas.pay.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 预支付结果。
 */
@Data
@ApiModel("预支付结果")
public class PrepayVO {
    private Long payRecordId;
    private Long orderId;
    private BigDecimal amount;
    private String channel;
    private String tradeNo;
    private Integer status;
}