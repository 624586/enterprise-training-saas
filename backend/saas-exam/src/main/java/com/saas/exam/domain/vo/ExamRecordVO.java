package com.saas.exam.domain.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 考试记录项。
 */
@Data
@ApiModel(description = "考试记录")
public class ExamRecordVO {
    private Long id;
    private Long examId;
    private String examName;
    private Integer score;
    private Integer totalScore;
    private Integer duration;
    private LocalDateTime commitTime;
    private Integer status;
}
