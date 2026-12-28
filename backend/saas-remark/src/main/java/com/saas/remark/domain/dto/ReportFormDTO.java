package com.saas.remark.domain.dto;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 举报参数。
 */
@Data
@ApiModel("举报参数")
public class ReportFormDTO {

    @NotBlank(message = "业务类型不能为空")
    private String bizType;

    @NotNull(message = "业务id不能为空")
    private Long bizId;

    @NotBlank(message = "举报原因不能为空")
    private String reason;
}