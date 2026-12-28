package com.saas.api.dto.user;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 企业入驻申请视图，供个人查询与平台审核列表共用。
 */
@Data
public class EnterpriseApplicationVO {
    private Long id;
    private Long applicantUserId;
    private String applicantName;
    private String applicantPhone;
    private String companyName;
    private String companyCode;
    private String contactName;
    private String contactPhone;
    private String industry;
    private String employeeScale;
    private String city;
    private String address;
    private String socialCreditCode;
    private String remark;
    private Integer status;
    private String rejectReason;
    private Long tenantId;
    private LocalDateTime reviewTime;
    private LocalDateTime createTime;
}