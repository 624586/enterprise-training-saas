package com.saas.tenant.domain.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 企业邀请码。
 * <p>员工凭邀请码加入对应企业。</p>
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("invite_code")
public class InviteCode implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属企业 id */
    private Long tenantId;

    /** 邀请码 */
    private String code;

    /** 加入后默认部门 id */
    private Long departmentId;

    /** 加入后默认角色 id */
    private Long roleId;

    /** 最大使用次数，0 表示不限 */
    private Integer maxTimes;

    /** 已使用次数 */
    private Integer usedTimes;

    /** 过期时间 */
    private LocalDateTime expireTime;

    /** 状态：1启用 0停用 */
    private Integer status;

    /** 创建人（企业管理员） */
    private Long createBy;

    /** 创建时间（自动填充） */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间（自动填充） */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 逻辑删除标记 */
    @TableLogic
    private Integer deleted;
}
