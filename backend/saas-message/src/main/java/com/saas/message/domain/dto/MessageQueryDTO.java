package com.saas.message.domain.dto;

import com.saas.common.domain.query.PageQuery;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 消息中心查询参数。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel(description = "消息中心查询参数")
public class MessageQueryDTO extends PageQuery {

    @ApiModelProperty("消息类型：1系统 2学习提醒 3考试提醒 4公告 5推送通知")
    private Integer type;

    @ApiModelProperty("读取状态：0未读 1已读")
    private Integer readFlag;

    @ApiModelProperty("标题或内容关键字")
    private String keyword;
}