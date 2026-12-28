package com.saas.message.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.util.List;

/**
 * 创建公告参数。
 */
@Data
@ApiModel("创建公告参数")
public class NoticeFormDTO {

    @ApiModelProperty(value = "公告标题", required = true)
    @NotBlank(message = "公告标题不能为空")
    private String title;

    @ApiModelProperty("公告内容")
    private String content;

    @ApiModelProperty("目标类型：1全员 2指定员工")
    private Integer targetType = 1;

    @ApiModelProperty("指定员工 id 列表（targetType=2 时使用）")
    private List<Long> employeeIds;
}