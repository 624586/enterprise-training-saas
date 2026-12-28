package com.saas.tenant.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.api.dto.platform.PlatformStatsDTO;
import com.saas.api.dto.tenant.CreateTenantDTO;
import com.saas.api.dto.tenant.TenantBrandingDTO;
import com.saas.api.dto.tenant.TenantSimpleDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.tenant.domain.dto.TenantFormDTO;
import com.saas.tenant.domain.po.Tenant;
import com.saas.tenant.domain.vo.TenantVO;

import java.util.List;

/**
 * 企业租户业务接口。
 */
public interface ITenantService extends IService<Tenant> {

    Long createTenant(TenantFormDTO dto);

    PageDTO<TenantVO> pageTenants(PageQuery query, String keyword, Integer status);

    TenantVO getTenantDetail(Long id);

    boolean updateTenant(Long id, TenantFormDTO dto);

    boolean updateStatus(Long id, Integer status);

    boolean updateBranding(Long id, TenantBrandingDTO dto);

    List<TenantSimpleDTO> listSimple(List<Long> ids);

    Long createTenant(CreateTenantDTO dto);

    PlatformStatsDTO platformStats();

    PageDTO<TenantSimpleDTO> platformTenantPage(PageQuery query, String keyword, Integer status);
}
