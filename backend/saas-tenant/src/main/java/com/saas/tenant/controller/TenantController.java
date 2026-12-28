package com.saas.tenant.controller;

import com.saas.api.dto.platform.PlatformStatsDTO;
import com.saas.api.dto.tenant.CreateTenantDTO;
import com.saas.api.dto.tenant.TenantBrandingDTO;
import com.saas.api.dto.tenant.TenantSimpleDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.tenant.domain.dto.TenantFormDTO;
import com.saas.tenant.domain.vo.TenantVO;
import com.saas.tenant.service.ITenantService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 企业租户接口。
 * <p>带 /internal 前缀的接口仅供服务间调用（Feign），网关不向前端开放。</p>
 */
@Api(tags = "企业租户")
@RestController
@RequestMapping("/tenants")
@RequiredArgsConstructor
public class TenantController {

    /** 平台超级管理员角色编码，与网关注入的 platform-role 请求头一致。 */
    private static final String PLATFORM_ROLE_ADMIN = "PLATFORM_ADMIN";

    private final ITenantService tenantService;

    @ApiOperation("创建企业（仅平台超管）")
    @PostMapping
    public R<Long> createTenant(@Valid @RequestBody TenantFormDTO dto,
                                @RequestHeader(value = "platform-role", required = false) String platformRole) {
        requirePlatformAdmin(platformRole);
        return R.ok(tenantService.createTenant(dto));
    }

    /** 内部接口：用户服务代为创建企业（自助建企）。 */
    @ApiOperation("内部创建企业")
    @PostMapping("/internal/create")
    public R<Long> internalCreate(@RequestBody CreateTenantDTO dto) {
        return R.ok(tenantService.createTenant(dto));
    }

    @ApiOperation("分页检索企业")
    @GetMapping("/page")
    public R<PageDTO<TenantVO>> pageTenants(PageQuery query,
                                            @RequestParam(value = "keyword", required = false) String keyword,
                                            @RequestParam(value = "status", required = false) Integer status) {
        return R.ok(tenantService.pageTenants(query, keyword, status));
    }

    /** 内部接口：平台运营服务更新企业展示名称与 Logo。 */
    @ApiOperation("内部更新企业品牌资料")
    @PutMapping("/internal/platform/{id}/branding")
    public R<Boolean> updateBrandingInternal(@PathVariable("id") Long id,
                                             @RequestBody TenantBrandingDTO dto) {
        return R.ok(tenantService.updateBranding(id, dto));
    }

    @ApiOperation("编辑企业信息（仅平台超管）")
    @PutMapping("/{id}")
    public R<Boolean> updateTenant(@PathVariable("id") Long id,
                                   @Valid @RequestBody TenantFormDTO dto,
                                   @RequestHeader(value = "platform-role", required = false) String platformRole) {
        requirePlatformAdmin(platformRole);
        return R.ok(tenantService.updateTenant(id, dto));
    }

    @ApiOperation("启用、停用或标记企业状态")
    @PutMapping("/{id}/status")
    public R<Boolean> updateStatus(@PathVariable("id") Long id, @RequestParam("status") Integer status) {
        return R.ok(tenantService.updateStatus(id, status));
    }

    @ApiOperation("平台企业分页（内部）")
    @GetMapping("/internal/platform/page")
    public R<PageDTO<TenantSimpleDTO>> platformTenantPage(
            PageQuery query,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "status", required = false) Integer status) {
        return R.ok(tenantService.platformTenantPage(query, keyword, status));
    }

    @ApiOperation("平台经营统计（内部）")
    @GetMapping("/internal/platform/stats")
    public R<PlatformStatsDTO> platformStats() {
        return R.ok(tenantService.platformStats());
    }

    /** 批量查询企业简要信息，供认证服务组装用户可进入的企业列表。 */
    @ApiOperation("批量查询企业简版信息")
    @GetMapping("/batch")
    public R<List<TenantSimpleDTO>> batch(@RequestParam("ids") List<Long> ids) {
        return R.ok(tenantService.listSimple(ids));
    }

    @ApiOperation("查询企业详情")
    @GetMapping("/{id}")
    public R<TenantVO> getTenant(@PathVariable("id") Long id) {
        return R.ok(tenantService.getTenantDetail(id));
    }

    /** 企业创建与资料修改只能由平台超级管理员执行。 */
    private void requirePlatformAdmin(String platformRole) {
        if (!PLATFORM_ROLE_ADMIN.equals(platformRole)) {
            throw new BizException(403, "企业信息由平台统一维护，企业管理员不可创建或修改");
        }
    }}
