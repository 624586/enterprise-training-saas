package com.saas.push.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 推送进度。
 */
@Data
@ApiModel(description = "推送进度")
public class PushProgressVO {
    private Long taskId;
    private Integer total;
    private Integer success;
    private Integer fail;
    private Integer pending;
    private Integer withdrawn;
    private Integer status;
    private Integer completionRate;
}
