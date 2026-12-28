package com.saas.promotion.domain.dto;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import java.util.List;

/**
 * 发放优惠券参数。
 */
@Data
@ApiModel("发放优惠券参数")
public class IssueCouponDTO {

    @NotEmpty(message = "接收用户不能为空")
    private List<Long> userIds;
}