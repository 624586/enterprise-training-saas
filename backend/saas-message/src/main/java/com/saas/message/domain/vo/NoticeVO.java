package com.saas.message.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 公告视图对象。
 */
@Data
@ApiModel("公告")
public class NoticeVO {

    private Long id;
    private String title;
    private String content;

    @ApiModelProperty("1全员 2指定员工")
    private Integer targetType;

    private Long createBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}