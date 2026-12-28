package com.saas.remark.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 私信视图。
 */
@Data
@ApiModel("私信")
public class PrivateMessageVO {
    private Long id;
    private Long fromUserId;
    private Long toUserId;
    private String content;
    private Integer readFlag;
    private LocalDateTime createTime;
}