package com.saas.trade.domain.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订阅订单。
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("`order`")
public class Order implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long tenantId;
    private Long userId;
    private Long planId;
    private Integer seats;
    private Integer months;
    /** 0购买/续费，1当前订阅增加席位。 */
    private Integer changeType;
    private Long subscriptionId;
    private Integer previousSeats;
    private Long userCouponId;
    private BigDecimal totalAmount;
    private BigDecimal discountAmount;
    private BigDecimal realAmount;

    /** 1待支付 2已支付 3已取消 4已完成 5已退款 */
    private Integer status;

    private LocalDateTime payTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
