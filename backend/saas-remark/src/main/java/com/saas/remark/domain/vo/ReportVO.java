package com.saas.remark.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 举报视图。
 */
@Data
@ApiModel("举报")
public class ReportVO {
    private Long id;
    private String bizType;
    private Long bizId;
    private Long userId;
    private String reason;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}