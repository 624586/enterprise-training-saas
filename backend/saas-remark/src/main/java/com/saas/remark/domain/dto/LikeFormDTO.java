package com.saas.remark.domain.dto;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 点赞参数。
 */
@Data
@ApiModel("点赞参数")
public class LikeFormDTO {

    @NotBlank(message = "业务类型不能为空")
    private String bizType;

    @NotNull(message = "业务id不能为空")
    private Long bizId;
}