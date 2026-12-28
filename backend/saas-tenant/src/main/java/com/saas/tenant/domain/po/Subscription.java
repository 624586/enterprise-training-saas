package com.saas.tenant.domain.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 企业订阅。
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("subscription")
public class Subscription implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long tenantId;
    private Long planId;
    private Integer seats;
    /** 当前订阅到期后生效的席位数；为空表示没有排期变更。 */
    private Integer pendingSeats;
    private LocalDateTime pendingSeatsEffectiveAt;
    private LocalDateTime startTime;
    private LocalDateTime endTime;

    /** 0待生效 1生效 2到期 3取消 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
