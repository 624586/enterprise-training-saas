package com.saas.remark.domain.dto;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 发送私信参数。
 */
@Data
@ApiModel("发送私信参数")
public class PrivateMessageSendDTO {

    @NotNull(message = "接收人不能为空")
    private Long toUserId;

    @NotBlank(message = "私信内容不能为空")
    private String content;
}