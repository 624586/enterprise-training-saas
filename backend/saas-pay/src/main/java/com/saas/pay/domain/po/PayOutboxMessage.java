package com.saas.pay.domain.po;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 支付与退款回调的本地消息记录。
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("pay_outbox_message")
public class PayOutboxMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final int STATUS_PENDING = 0;
    public static final int STATUS_PROCESSING = 1;
    public static final int STATUS_COMPLETED = 2;

    public static final String TYPE_PAYMENT_SUCCESS = "PAYMENT_SUCCESS";
    public static final String TYPE_REFUND_APPROVED = "REFUND_APPROVED";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long tenantId;

    /** 消息类型。 */
    private String eventType;

    /** 关联的支付记录 ID 或退款申请 ID。 */
    private Long aggregateId;

    /** 回调参数的 JSON 快照，保证重试使用相同参数。 */
    private String payload;

    /** 0待投递 1投递中 2已完成。 */
    private Integer status;

    /** 已领取投递次数，也作为并发重试的 fencing token。 */
    private Integer attempts;

    private LocalDateTime nextRetryTime;
    private LocalDateTime lockedUntil;
    private String lastError;
    private LocalDateTime completedTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic(value = "0", delval = "1")
    private Integer deleted;
}
