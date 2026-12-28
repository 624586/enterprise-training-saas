package com.saas.api.dto.tenant;

import lombok.Data;

/**
 * 企业品牌资料更新参数。
 */
@Data
public class TenantBrandingDTO {

    /** 企业展示名称。 */
    private String name;

    /** 企业 LOGO 地址或站内媒体路径。 */
    private String logo;
}
