package com.saas.remark.domain.dto;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 举报审核参数。
 */
@Data
@ApiModel("举报审核参数")
public class ReportAuditDTO {

    /** 1已处理 2驳回 */
    @NotNull(message = "审核状态不能为空")
    private Integer status;
}