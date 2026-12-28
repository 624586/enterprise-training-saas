package com.saas.platform.domain.dto;

import lombok.Data;
import lombok.experimental.Accessors;

/** 网关提交的企业业务变更审计元数据，不包含请求正文。 */
@Data
@Accessors(chain = true)
public class PlatformAuditIngestDTO {

    private Long tenantId;
    private Long operatorId;
    private String operatorRole;
    private String action;
    private String resourceType;
    private String resourceId;
    /** 1 成功，2 失败。 */
    private Integer status;
    private String summary;
}
