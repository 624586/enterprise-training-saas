package com.saas.exam.domain.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 提交考试参数。
 */
@Data
@ApiModel(description = "提交考试")
public class SubmitExamDTO {

    @ApiModelProperty("用时（秒）")
    private Integer duration = 0;

    @ApiModelProperty("作答明细")
    private List<Detail> details;

    @Data
    @ApiModel(description = "单题作答")
    public static class Detail {
        @ApiModelProperty("题目 id")
        @NotNull
        private Long questionId;

        @ApiModelProperty("学员答案")
        private String answer;
    }
}
