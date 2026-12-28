package com.saas.pay.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退款申请视图。
 */
@Data
@ApiModel("退款申请")
public class RefundVO {
    private Long id;
    private Long orderId;
    private BigDecimal amount;
    private String reason;
    private Integer status;
    private LocalDateTime createTime;
}