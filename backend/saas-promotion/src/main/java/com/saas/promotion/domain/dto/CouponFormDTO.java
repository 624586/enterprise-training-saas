package com.saas.promotion.domain.dto;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券表单。
 */
@Data
@ApiModel("优惠券表单")
public class CouponFormDTO {

    @NotBlank(message = "优惠券名称不能为空")
    private String name;

    @NotNull(message = "优惠券类型不能为空")
    private Integer type;

    @NotNull(message = "优惠值不能为空")
    @DecimalMin(value = "0.01", message = "优惠值必须大于0")
    private BigDecimal discount;

    @NotNull(message = "门槛不能为空")
    @DecimalMin(value = "0.00", message = "门槛不能小于0")
    private BigDecimal threshold;

    @NotNull(message = "发行总量不能为空")
    @Min(value = 1, message = "发行总量至少为1")
    private Integer totalNum;

    @Min(value = 1, message = "每人限领至少为1")
    private Integer perLimit = 1;

    private LocalDateTime beginTime;
    private LocalDateTime endTime;
}