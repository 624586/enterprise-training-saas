package com.saas.promotion.service.impl;

import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.dto.promotion.PlatformExchangeCodeDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.promotion.domain.dto.ExchangeCodeBatchDTO;
import com.saas.promotion.domain.po.ExchangeCode;
import com.saas.promotion.mapper.ExchangeCodeMapper;
import com.saas.promotion.service.IExchangeCodeService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 兑换码业务实现：平台生成兑换码，企业管理员凭码兑换关联目标。
 * <p>兑换码状态：0未使用 1已使用。</p>
 */
@Service
@RequiredArgsConstructor
public class ExchangeCodeServiceImpl extends ServiceImpl<ExchangeCodeMapper, ExchangeCode>
        implements IExchangeCodeService {

    /** 兑换码状态 */
    private static final int STATUS_UNUSED = 0;
    private static final int STATUS_USED = 1;
    /** 平台发行码使用 0 作为租户范围。 */
    private static final long PLATFORM_TENANT_ID = 0L;

    /** 兑换码长度与字符集：12 位大写字母与数字 */
    private static final int CODE_LENGTH = 12;

    @Override
    @Transactional
    public List<String> createPlatformBatch(ExchangeCodeBatchDTO dto) {
        if (dto == null || dto.getCount() == null || dto.getCount() < 1 || dto.getCount() > 1000) {
            throw new BizException("生成数量需在1到1000之间");
        }
        int count = dto.getCount();

        List<String> codes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String code = generateUniqueCode();
            save(new ExchangeCode()
                    .setTenantId(PLATFORM_TENANT_ID)
                    .setCode(code)
                    .setTargetId(dto.getTargetId())
                    .setStatus(STATUS_UNUSED)
                    .setExpireTime(dto.getExpireTime()));
            codes.add(code);
        }
        return codes;
    }

    /** 生成全局唯一的兑换码，碰撞时重新生成。 */
    private String generateUniqueCode() {
        while (true) {
            String code = RandomUtil.randomStringUpper(CODE_LENGTH);
            if (baseMapper.countByCode(code) == 0) {
                return code;
            }
        }
    }

    /**
     * 兑换。
     * <p>前面的查询只用于给出明确的错误信息；真正的占用由条件更新完成
     * （只有状态仍为未使用时才会成功），因此并发兑换同一个码时只有一方能成功。</p>
     */
    @Override
    @Transactional
    public Long redeem(String code) {
        Long tenantId = requireTenant();
        String normalizedCode = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        ExchangeCode exchangeCode = baseMapper.findForRedemption(tenantId, normalizedCode);
        if (exchangeCode == null) {
            throw new BizException("兑换码不存在");
        }
        if (exchangeCode.getStatus() != null && exchangeCode.getStatus() == STATUS_USED) {
            throw new BizException("兑换码已使用");
        }
        if (exchangeCode.getExpireTime() != null && exchangeCode.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new BizException("兑换码已过期");
        }

        int updatedRows = baseMapper.redeem(tenantId, normalizedCode);
        if (updatedRows != 1) {
            throw new BizException("兑换码不可用");
        }
        return exchangeCode.getTargetId();
    }

    @Override
    public PageDTO<PlatformExchangeCodeDTO> pagePlatformCodes(PageQuery query, Integer status) {
        Page<ExchangeCode> page = baseMapper.pageAll(new Page<>(query.getPageNo(), query.getPageSize()), status);
        List<PlatformExchangeCodeDTO> codes = new ArrayList<>();
        for (ExchangeCode exchangeCode : page.getRecords()) {
            PlatformExchangeCodeDTO dto = new PlatformExchangeCodeDTO();
            BeanUtils.copyProperties(exchangeCode, dto);
            codes.add(dto);
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), codes);
    }

    private Long requireTenant() {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        return tenantId;
    }
}
