package com.saas.tenant.domain.dto;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * 套餐表单。
 */
@Data
@ApiModel("套餐表单")
public class PlanFormDTO {

    @NotBlank(message = "套餐名称不能为空")
    private String name;

    @NotNull(message = "最小人数不能为空")
    @Min(value = 1, message = "最小人数至少为1")
    private Integer minSeats;

    @NotNull(message = "最大人数不能为空")
    @Min(value = 1, message = "最大人数至少为1")
    private Integer maxSeats;

    @NotNull(message = "价格不能为空")
    @DecimalMin(value = "0.00", message = "价格不能小于0")
    private BigDecimal price;

    @NotNull(message = "有效期不能为空")
    @Min(value = 1, message = "有效期至少1个月")
    private Integer months;

    private String features;
}