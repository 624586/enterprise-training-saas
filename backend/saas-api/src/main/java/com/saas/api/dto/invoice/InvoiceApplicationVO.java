package com.saas.api.dto.invoice;

import lombok.Data;

import java.time.LocalDateTime;

/** 发票申请列表展示信息。 */
@Data
public class InvoiceApplicationVO {
    private Long id;
    private Long tenantId;
    private String tenantName;
    private Long billId;
    private Long applicantId;
    private String invoiceTitle;
    private String taxNumber;
    /** 0待处理 1已开具 2已驳回 */
    private Integer status;
    private String invoiceNumber;
    private String downloadUrl;
    private String rejectReason;
    private LocalDateTime appliedTime;
    private LocalDateTime handledTime;
    private LocalDateTime createTime;
}
