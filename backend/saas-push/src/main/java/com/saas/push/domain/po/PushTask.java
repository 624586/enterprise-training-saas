package com.saas.push.domain.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 推送任务。
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("push_task")
public class PushTask implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long tenantId;
    private String title;

    /** 推送内容：1课程 2考试 3通知 */
    private Integer contentType;

    /** 目标：1全员 2部门 3名单 */
    private Integer targetType;

    /** 目标值：部门id 或 员工id列表(逗号分隔) */
    private String targetValue;

    private Long courseId;
    private Long examId;
    private LocalDateTime deadline;

    /** 是否必学 */
    private Integer required;

    private Integer total;
    private Integer success;
    private Integer fail;

    /** 状态：0待执行 1执行中 2完成 3失败 4已撤回 */
    private Integer status;

    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
