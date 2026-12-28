package com.saas.api.dto.invoice;

import lombok.Data;

/** 企业申请账单发票参数。 */
@Data
public class InvoiceApplicationCreateDTO {
    private Long billId;
    private String invoiceTitle;
    private String taxNumber;
}
