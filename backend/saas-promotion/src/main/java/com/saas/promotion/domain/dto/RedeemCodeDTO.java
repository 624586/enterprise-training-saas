package com.saas.promotion.domain.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 兑换码核销参数。
 */
@Data
public class RedeemCodeDTO {
    @NotBlank(message = "兑换码不能为空")
    private String code;
}
