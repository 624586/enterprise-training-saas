package com.saas.message.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import java.util.List;

/**
 * 批量发送站内信参数。
 */
@Data
@ApiModel("批量发送站内信参数")
public class MessageBatchSendDTO {

    @ApiModelProperty(value = "接收员工 id 列表", required = true)
    @NotEmpty(message = "接收员工不能为空")
    private List<Long> userIds;

    @ApiModelProperty(value = "标题", required = true)
    @NotBlank(message = "消息标题不能为空")
    private String title;

    @ApiModelProperty("消息内容")
    private String content;

    @ApiModelProperty("消息类型：1系统 2学习提醒 3考试提醒 4公告 5推送通知")
    private Integer type = 1;
}