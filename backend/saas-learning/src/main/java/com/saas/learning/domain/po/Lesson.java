package com.saas.learning.domain.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 指派学习（我的课表）。
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("lesson")
public class Lesson implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long tenantId;
    private Long employeeId;
    private Long courseId;

    /** 来源：1指派 2推送 3自主 */
    private Integer source;

    /** 关联推送任务 */
    private Long pushTaskId;

    /** 完成期限 */
    private LocalDateTime deadline;

    /** 状态：0未开始 1学习中 2已完成 3已过期 */
    private Integer status;

    private Long latestSectionId;
    private LocalDateTime latestLearnTime;
    private Integer learnedSections;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
