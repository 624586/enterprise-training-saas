package com.saas.push.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 推送任务信息。
 */
@Data
@ApiModel(description = "推送任务")
public class PushTaskVO {
    private Long id;
    private String title;
    private Long courseId;
    private Integer targetType;
    private Integer total;
    private Integer success;
    private Integer fail;
    private Integer status;
    private LocalDateTime deadline;
    private LocalDateTime createTime;
}
