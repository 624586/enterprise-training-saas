package com.saas.remark.domain.vo;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评论视图。
 */
@Data
@ApiModel("评论")
public class CommentVO {
    private Long id;
    private String bizType;
    private Long bizId;
    private Long userId;
    private Long parentId;
    private String content;
    private LocalDateTime createTime;
}