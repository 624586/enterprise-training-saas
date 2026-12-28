package com.saas.remark.domain.dto;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 评论参数。
 */
@Data
@ApiModel("评论参数")
public class CommentFormDTO {

    @NotBlank(message = "业务类型不能为空")
    private String bizType;

    @NotNull(message = "业务id不能为空")
    private Long bizId;

    private Long parentId = 0L;

    @NotBlank(message = "评论内容不能为空")
    private String content;
}