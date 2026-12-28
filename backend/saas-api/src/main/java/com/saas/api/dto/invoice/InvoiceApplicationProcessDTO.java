package com.saas.api.dto.invoice;

import lombok.Data;

/** 平台管理员开具或驳回发票申请的处理信息。 */
@Data
public class InvoiceApplicationProcessDTO {
    private String invoiceNumber;
    private String downloadUrl;
    private String rejectReason;
}
