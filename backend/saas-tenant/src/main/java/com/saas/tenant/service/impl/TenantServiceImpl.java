package com.saas.tenant.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.dto.platform.PlatformStatsDTO;
import com.saas.api.dto.tenant.CreateTenantDTO;
import com.saas.api.dto.tenant.TenantBrandingDTO;
import com.saas.api.dto.tenant.TenantSimpleDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.tenant.domain.dto.TenantFormDTO;
import com.saas.tenant.domain.po.Bill;
import com.saas.tenant.domain.po.Tenant;
import com.saas.tenant.domain.vo.TenantVO;
import com.saas.tenant.mapper.BillMapper;
import com.saas.tenant.mapper.TenantMapper;
import com.saas.tenant.service.ITenantService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 企业租户业务实现。
 * <p>企业状态：0试用 1正常 2欠费 3停用。新建企业默认为正常状态。</p>
 */
@Service
@RequiredArgsConstructor
public class TenantServiceImpl extends ServiceImpl<TenantMapper, Tenant> implements ITenantService {

    /** 企业状态 */
    private static final int STATUS_TRIAL = 0;
    private static final int STATUS_NORMAL = 1;
    private static final int STATUS_OVERDUE = 2;
    private static final int STATUS_DISABLED = 3;

    /** 账单状态：1已支付 */
    private static final int BILL_STATUS_PAID = 1;

    /** 平台统计中“即将到期”的时间窗口（天） */
    private static final int EXPIRING_SOON_DAYS = 30;

    private final BillMapper billMapper;

    // ==================== 创建与修改 ====================

    @Override
    @Transactional
    public Long createTenant(TenantFormDTO dto) {
        return saveNewTenant(dto.getName(), dto.getCode(), dto.getLogo(), dto.getDomain(),
                dto.getContactName(), dto.getContactPhone(), dto.getExpireTime());
    }

    @Override
    @Transactional
    public Long createTenant(CreateTenantDTO dto) {
        return saveNewTenant(dto.getName(), dto.getCode(), dto.getLogo(), dto.getDomain(),
                dto.getContactName(), dto.getContactPhone(), dto.getExpireTime());
    }

    /** 新建企业：企业编码必须唯一，新建后默认为正常状态。 */
    private Long saveNewTenant(String name, String code, String logo, String domain,
                               String contactName, String contactPhone, LocalDateTime expireTime) {
        checkCodeNotUsed(code, null);
        Tenant tenant = new Tenant()
                .setName(name)
                .setCode(code)
                .setLogo(logo)
                .setDomain(domain)
                .setContactName(contactName)
                .setContactPhone(contactPhone)
                .setStatus(STATUS_NORMAL)
                .setExpireTime(expireTime);
        save(tenant);
        return tenant.getId();
    }

    @Override
    @Transactional
    public boolean updateTenant(Long id, TenantFormDTO dto) {
        Tenant tenant = requireTenant(id);
        checkCodeNotUsed(dto.getCode(), id);

        tenant.setName(dto.getName())
                .setCode(dto.getCode())
                .setLogo(dto.getLogo())
                .setDomain(dto.getDomain())
                .setContactName(dto.getContactName())
                .setContactPhone(dto.getContactPhone())
                .setExpireTime(dto.getExpireTime());
        return updateById(tenant);
    }

    /**
     * 校验企业编码未被占用。
     *
     * @param excludeId 修改场景下排除自身；新建时传 null
     */
    private void checkCodeNotUsed(String code, Long excludeId) {
        var query = lambdaQuery().eq(Tenant::getCode, code);
        if (excludeId != null) {
            query.ne(Tenant::getId, excludeId);
        }
        if (query.count() > 0) {
            throw new BizException("企业编码已存在");
        }
    }

    @Override
    @Transactional
    public boolean updateStatus(Long id, Integer status) {
        if (status == null || status < STATUS_TRIAL || status > STATUS_DISABLED) {
            throw new BizException("企业状态仅支持0试用、1正常、2欠费、3停用");
        }
        requireTenant(id);
        return lambdaUpdate().eq(Tenant::getId, id).set(Tenant::getStatus, status).update();
    }

    /** 平台维护企业展示名称与 Logo，不改动企业编码、联系人、订阅状态等运营资料。 */
    @Override
    @Transactional
    public boolean updateBranding(Long id, TenantBrandingDTO dto) {
        if (dto == null || !StringUtils.hasText(dto.getName())) {
            throw new BizException("企业展示名称不能为空");
        }
        String name = dto.getName().trim();
        String logo = StringUtils.hasText(dto.getLogo()) ? dto.getLogo().trim() : null;
        if (name.length() > 100) {
            throw new BizException("企业展示名称不能超过100个字符");
        }
        if (logo != null && logo.length() > 255) {
            throw new BizException("企业 Logo 地址不能超过255个字符");
        }
        Tenant tenant = requireTenant(id);
        // updateById 默认跳过 null 字段；这里需要支持清空 Logo，因此显式写入 SQL NULL。
        return lambdaUpdate()
                .eq(Tenant::getId, tenant.getId())
                .set(Tenant::getName, name)
                .set(Tenant::getLogo, logo)
                .set(Tenant::getUpdateTime, LocalDateTime.now())
                .update();
    }

    // ==================== 查询 ====================

    @Override
    public PageDTO<TenantVO> pageTenants(PageQuery query, String keyword, Integer status) {
        Page<Tenant> page = pageByKeywordAndStatus(query, keyword, status);

        List<TenantVO> list = new ArrayList<>();
        for (Tenant tenant : page.getRecords()) {
            TenantVO vo = new TenantVO();
            BeanUtils.copyProperties(tenant, vo);
            list.add(vo);
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    @Override
    public PageDTO<TenantSimpleDTO> platformTenantPage(PageQuery query, String keyword, Integer status) {
        Page<Tenant> page = pageByKeywordAndStatus(query, keyword, status);

        List<TenantSimpleDTO> list = new ArrayList<>();
        for (Tenant tenant : page.getRecords()) {
            TenantSimpleDTO dto = new TenantSimpleDTO();
            BeanUtils.copyProperties(tenant, dto);
            list.add(dto);
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    /**
     * 企业分页查询的公共条件：状态可选过滤；关键字模糊匹配名称、编码、联系电话。
     * 两个分页接口共用此逻辑，保证口径一致。
     */
    private Page<Tenant> pageByKeywordAndStatus(PageQuery query, String keyword, Integer status) {
        boolean hasKeyword = StringUtils.hasText(keyword);
        return lambdaQuery()
                .eq(status != null, Tenant::getStatus, status)
                .and(hasKeyword, wrapper -> wrapper
                        .like(Tenant::getName, keyword)
                        .or()
                        .like(Tenant::getCode, keyword)
                        .or()
                        .like(Tenant::getContactPhone, keyword))
                .orderByDesc(Tenant::getCreateTime)
                .page(new Page<>(query.getPageNo(), query.getPageSize()));
    }

    @Override
    public List<TenantSimpleDTO> listSimple(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        List<TenantSimpleDTO> result = new ArrayList<>();
        for (Tenant tenant : listByIds(ids)) {
            TenantSimpleDTO dto = new TenantSimpleDTO();
            BeanUtils.copyProperties(tenant, dto);
            result.add(dto);
        }
        return result;
    }

    @Override
    public TenantVO getTenantDetail(Long id) {
        Tenant tenant = requireTenant(id);
        TenantVO vo = new TenantVO();
        BeanUtils.copyProperties(tenant, vo);
        return vo;
    }

    private Tenant requireTenant(Long id) {
        Tenant tenant = getById(id);
        if (tenant == null) {
            throw new BizException("企业不存在");
        }
        return tenant;
    }

    // ==================== 平台统计 ====================

    @Override
    public PlatformStatsDTO platformStats() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime monthStart = now.withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withNano(0);

        PlatformStatsDTO dto = new PlatformStatsDTO();
        dto.setTotalTenants(lambdaQuery().count());
        dto.setActiveTenants(lambdaQuery().eq(Tenant::getStatus, STATUS_NORMAL).count());
        dto.setTrialTenants(lambdaQuery().eq(Tenant::getStatus, STATUS_TRIAL).count());
        dto.setDisabledTenants(lambdaQuery().in(Tenant::getStatus, STATUS_OVERDUE, STATUS_DISABLED).count());
        dto.setExpiringSoonTenants(lambdaQuery().eq(Tenant::getStatus, STATUS_NORMAL)
                .between(Tenant::getExpireTime, now, now.plusDays(EXPIRING_SOON_DAYS)).count());

        // 收入统计只计算已支付账单，并保留到分。
        List<Bill> paidBills = billMapper.selectList(new LambdaQueryWrapper<Bill>()
                .eq(Bill::getStatus, BILL_STATUS_PAID));
        BigDecimal totalRevenue = BigDecimal.ZERO;
        BigDecimal monthRevenue = BigDecimal.ZERO;
        for (Bill bill : paidBills) {
            if (bill.getPayAmount() == null) {
                continue;
            }
            BigDecimal amount = bill.getPayAmount();
            totalRevenue = totalRevenue.add(amount);
            boolean paidThisMonth = bill.getPayTime() != null && !bill.getPayTime().isBefore(monthStart);
            if (paidThisMonth) {
                monthRevenue = monthRevenue.add(amount);
            }
        }
        dto.setTotalRevenue(totalRevenue);
        dto.setCurrentMonthRevenue(monthRevenue);
        return dto;
    }


}
