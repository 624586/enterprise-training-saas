package com.saas.api.client;

import com.saas.api.dto.platform.PlatformStatsDTO;
import com.saas.api.dto.tenant.CreateTenantDTO;
import com.saas.api.dto.tenant.InviteCodeDTO;
import com.saas.api.dto.tenant.TenantSimpleDTO;
import com.saas.api.dto.tenant.TenantBrandingDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 租户服务 Feign 客户端，调用 saas-tenant-service。
 * <p>包括企业、邀请码、平台经营等接口。路径与服务端控制器一一对应，修改时需两端同步。</p>
 */
@FeignClient(contextId = "tenant", value = "saas-tenant-service")
public interface TenantClient {

    /** 校验邀请码是否可用，不占用使用次数。 */
    @GetMapping("/invite-codes/{code}/validate")
    R<InviteCodeDTO> validateInviteCode(@PathVariable("code") String code);

    /** 使用邀请码：校验通过后占用一次使用次数。 */
    @PostMapping("/invite-codes/{code}/use")
    R<InviteCodeDTO> useInviteCode(@PathVariable("code") String code);

    /** 批量查询企业简要信息。 */
    @GetMapping("/tenants/batch")
    R<List<TenantSimpleDTO>> getTenants(@RequestParam("ids") List<Long> ids);

    /** 平台端企业分页（内部接口）。 */
    @GetMapping("/tenants/internal/platform/page")
    R<PageDTO<TenantSimpleDTO>> platformTenantPage(@RequestParam("pageNo") Integer pageNo,
                                                    @RequestParam("pageSize") Integer pageSize,
                                                    @RequestParam(value = "keyword", required = false) String keyword,
                                                    @RequestParam(value = "status", required = false) Integer status);

    /** 平台端修改企业状态。 */
    @PutMapping("/tenants/{id}/status")
    R<Boolean> updateTenantStatus(@PathVariable("id") Long id, @RequestParam("status") Integer status);

    /** 平台端更新企业品牌资料（内部接口）。 */
    @PutMapping("/tenants/internal/platform/{id}/branding")
    R<Boolean> updateTenantBranding(@PathVariable("id") Long id, @RequestBody TenantBrandingDTO dto);

    /** 平台经营统计（内部接口）。 */
    @GetMapping("/tenants/internal/platform/stats")
    R<PlatformStatsDTO> platformStats();

    /** 内部创建企业，用于用户自助建企。 */
    @PostMapping("/tenants/internal/create")
    R<Long> createTenant(@RequestBody CreateTenantDTO dto);
}
