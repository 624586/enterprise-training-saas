package com.saas.pay.domain.dto;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 退款审核参数。
 */
@Data
@ApiModel("退款审核参数")
public class RefundAuditDTO {

    @NotNull(message = "审核结果不能为空")
    private Boolean approved;
}