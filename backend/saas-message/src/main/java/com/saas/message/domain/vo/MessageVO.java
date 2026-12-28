package com.saas.message.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内信视图对象。
 */
@Data
@ApiModel("站内信")
public class MessageVO {

    private Long id;
    private String title;
    private String content;
    private Integer type;

    @ApiModelProperty("0未读 1已读")
    private Integer readFlag;

    private LocalDateTime createTime;
}