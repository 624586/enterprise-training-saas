package com.saas.message.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 提醒发送结果。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@ApiModel("提醒发送结果")
public class RemindResultVO {

    @ApiModelProperty("提醒类型：2学习提醒 3考试提醒")
    private Integer type;

    @ApiModelProperty("成功生成的消息数")
    private Integer total;
}