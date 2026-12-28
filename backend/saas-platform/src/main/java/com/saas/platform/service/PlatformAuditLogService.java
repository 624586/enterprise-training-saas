package com.saas.platform.service;

import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.platform.domain.dto.PlatformAuditIngestDTO;
import com.saas.platform.domain.po.PlatformAuditLog;

import java.util.function.Supplier;

/** 平台关键操作审计服务。 */
public interface PlatformAuditLogService {

    <T> R<T> execute(String action, String resourceType, String resourceId, Long tenantId,
                     String operatorRole, String summary, Supplier<R<T>> operation);

    PageDTO<PlatformAuditLog> page(PageQuery query, Long tenantId, Long operatorId,
                                   String action, String resourceId);

    /** 写入网关收集的企业业务变更审计记录。 */
    boolean recordBusinessMutation(PlatformAuditIngestDTO event);
}
