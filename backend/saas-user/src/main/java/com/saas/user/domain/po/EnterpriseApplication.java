package com.saas.user.domain.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 企业入驻申请。
 * <p>企业管理员注册时先落一条申请记录，平台审核通过后才创建租户并绑定管理员，
 * 因此申请人与租户的关联只在审核通过后才写入 tenantId。</p>
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("enterprise_application")
public class EnterpriseApplication implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 申请人的全局用户 ID */
    private Long applicantUserId;

    /** 企业名称 */
    private String companyName;

    /** 企业编码，作为租户唯一编码 */
    private String companyCode;

    /** 联系人姓名 */
    private String contactName;

    /** 联系电话 */
    private String contactPhone;

    /** 所属行业 */
    private String industry;

    /** 企业规模 */
    private String employeeScale;

    /** 所在城市 */
    private String city;

    /** 详细地址 */
    private String address;

    /** 统一社会信用代码 */
    private String socialCreditCode;

    /** 申请备注 */
    private String remark;

    /** 状态：0 待审核 1 已通过 2 已驳回 */
    private Integer status;

    /** 驳回原因，仅驳回时填写 */
    private String rejectReason;

    /** 审核通过后关联的租户 ID */
    private Long tenantId;

    /** 审核人用户 ID */
    private Long reviewBy;

    /** 审核时间 */
    private LocalDateTime reviewTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}