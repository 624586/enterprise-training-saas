package com.saas.tenant.service;

import com.saas.api.dto.invoice.InvoiceApplicationCreateDTO;
import com.saas.api.dto.invoice.InvoiceApplicationProcessDTO;
import com.saas.api.dto.invoice.InvoiceApplicationVO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;

/** 企业账单发票申请业务接口。 */
public interface IInvoiceApplicationService {

    InvoiceApplicationVO apply(InvoiceApplicationCreateDTO dto);

    PageDTO<InvoiceApplicationVO> tenantPage(PageQuery query);

    PageDTO<InvoiceApplicationVO> platformPage(Long tenantId, Integer status, PageQuery query);

    boolean issue(Long id, Long tenantId, Long handledBy, InvoiceApplicationProcessDTO dto);

    boolean reject(Long id, Long tenantId, Long handledBy, InvoiceApplicationProcessDTO dto);
}
