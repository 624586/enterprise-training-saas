package com.saas.tenant.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.saas.tenant.domain.po.InvoiceApplication;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 发票申请 Mapper。 */
public interface InvoiceApplicationMapper extends BaseMapper<InvoiceApplication> {

    /** 平台端跨企业分页查询，SQL 明确接受可选企业过滤。 */
    @InterceptorIgnore(tenantLine = "true")
    @Select({"<script>",
            "SELECT id, tenant_id AS tenantId, bill_id AS billId, applicant_id AS applicantId,",
            "invoice_title AS invoiceTitle, tax_number AS taxNumber, status, invoice_number AS invoiceNumber,",
            "download_url AS downloadUrl, reject_reason AS rejectReason, applied_time AS appliedTime,",
            "handled_time AS handledTime, handled_by AS handledBy, create_time AS createTime,",
            "update_time AS updateTime, deleted FROM invoice_application WHERE deleted = 0",
            "<if test='tenantId != null'> AND tenant_id = #{tenantId}</if>",
            "<if test='status != null'> AND status = #{status}</if>",
            "ORDER BY create_time DESC",
            "</script>"})
    IPage<InvoiceApplication> selectPlatformPage(Page<InvoiceApplication> page,
                                                 @Param("tenantId") Long tenantId,
                                                 @Param("status") Integer status);
}
