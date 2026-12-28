package com.saas.tenant.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.saas.api.dto.invoice.InvoiceApplicationCreateDTO;
import com.saas.api.dto.invoice.InvoiceApplicationProcessDTO;
import com.saas.api.dto.invoice.InvoiceApplicationVO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.tenant.domain.po.Bill;
import com.saas.tenant.domain.po.InvoiceApplication;
import com.saas.tenant.domain.po.Tenant;
import com.saas.tenant.mapper.BillMapper;
import com.saas.tenant.mapper.InvoiceApplicationMapper;
import com.saas.tenant.mapper.TenantMapper;
import com.saas.tenant.service.IInvoiceApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** 企业订阅账单发票申请业务实现。 */
@Service
@RequiredArgsConstructor
public class InvoiceApplicationServiceImpl implements IInvoiceApplicationService {

    private static final int BILL_STATUS_PAID = 1;
    private static final int STATUS_PENDING = 0;
    private static final int STATUS_ISSUED = 1;
    private static final int STATUS_REJECTED = 2;

    private final InvoiceApplicationMapper invoiceMapper;
    private final BillMapper billMapper;
    private final TenantMapper tenantMapper;

    @Override
    @Transactional
    public InvoiceApplicationVO apply(InvoiceApplicationCreateDTO dto) {
        Long tenantId = requireTenant();
        Long applicantId = UserContext.getUser();
        if (applicantId == null) {
            throw new BizException(401, "请先登录");
        }
        if (dto == null || dto.getBillId() == null || dto.getInvoiceTitle() == null
                || dto.getInvoiceTitle().trim().isEmpty()) {
            throw new BizException("账单和发票抬头不能为空");
        }
        if (dto.getInvoiceTitle().trim().length() > 200
                || (dto.getTaxNumber() != null && dto.getTaxNumber().trim().length() > 100)) {
            throw new BizException("发票抬头不能超过200个字符，税号不能超过100个字符");
        }

        Bill bill = billMapper.selectOne(new LambdaQueryWrapper<Bill>()
                .eq(Bill::getTenantId, tenantId)
                .eq(Bill::getId, dto.getBillId())
                .last("limit 1 for update"));
        if (bill == null) {
            throw new BizException("账单不存在");
        }
        if (!Objects.equals(bill.getStatus(), BILL_STATUS_PAID)) {
            throw new BizException("只有已支付账单可以申请发票");
        }

        long activeCount = invoiceMapper.selectCount(new LambdaQueryWrapper<InvoiceApplication>()
                .eq(InvoiceApplication::getTenantId, tenantId)
                .eq(InvoiceApplication::getBillId, bill.getId())
                .in(InvoiceApplication::getStatus, STATUS_PENDING, STATUS_ISSUED));
        if (activeCount > 0) {
            throw new BizException("该账单已有待处理或已开具的发票申请");
        }

        InvoiceApplication application = new InvoiceApplication()
                .setTenantId(tenantId)
                .setBillId(bill.getId())
                .setApplicantId(applicantId)
                .setInvoiceTitle(dto.getInvoiceTitle().trim())
                .setTaxNumber(trimToNull(dto.getTaxNumber()))
                .setStatus(STATUS_PENDING)
                .setAppliedTime(LocalDateTime.now());
        invoiceMapper.insert(application);
        return toVO(application);
    }

    @Override
    public PageDTO<InvoiceApplicationVO> tenantPage(PageQuery query) {
        Long tenantId = requireTenant();
        PageQuery condition = query == null ? new PageQuery() : query;
        Page<InvoiceApplication> page = new Page<>(condition.getPageNo(), condition.getPageSize());
        invoiceMapper.selectPage(page, new LambdaQueryWrapper<InvoiceApplication>()
                .eq(InvoiceApplication::getTenantId, tenantId)
                .orderByDesc(InvoiceApplication::getCreateTime));
        return toPageDTO(page.getTotal(), page.getPages(), page.getRecords());
    }

    @Override
    public PageDTO<InvoiceApplicationVO> platformPage(Long tenantId, Integer status, PageQuery query) {
        PageQuery condition = query == null ? new PageQuery() : query;
        Page<InvoiceApplication> page = new Page<>(condition.getPageNo(), condition.getPageSize());
        invoiceMapper.selectPlatformPage(page, tenantId, status);
        return toPageDTO(page.getTotal(), page.getPages(), page.getRecords());
    }

    @Override
    @Transactional
    public boolean issue(Long id, Long tenantId, Long handledBy, InvoiceApplicationProcessDTO dto) {
        if (dto == null || isBlank(dto.getInvoiceNumber()) || isBlank(dto.getDownloadUrl())) {
            throw new BizException("发票号码和下载链接不能为空");
        }
        if (dto.getInvoiceNumber().trim().length() > 100 || dto.getDownloadUrl().trim().length() > 1000) {
            throw new BizException("发票号码或下载链接长度超出限制");
        }
        if (!isSafeDownloadUrl(dto.getDownloadUrl().trim())) {
            throw new BizException("下载链接需使用 HTTP/HTTPS 地址或站内绝对路径");
        }
        return handle(id, tenantId, handledBy, application -> {
            Bill bill = billMapper.selectOne(new LambdaQueryWrapper<Bill>()
                    .eq(Bill::getTenantId, tenantId)
                    .eq(Bill::getId, application.getBillId())
                    .last("limit 1 for update"));
            if (bill == null || !Objects.equals(bill.getStatus(), BILL_STATUS_PAID)) {
                throw new BizException("关联账单已退款或无效，不能开具发票");
            }
            return application.setStatus(STATUS_ISSUED)
                    .setInvoiceNumber(dto.getInvoiceNumber().trim())
                    .setDownloadUrl(dto.getDownloadUrl().trim())
                    .setRejectReason(null);
        });
    }

    @Override
    @Transactional
    public boolean reject(Long id, Long tenantId, Long handledBy, InvoiceApplicationProcessDTO dto) {
        if (dto == null || isBlank(dto.getRejectReason())) {
            throw new BizException("请填写驳回原因");
        }
        if (dto.getRejectReason().trim().length() > 500) {
            throw new BizException("驳回原因不能超过500个字符");
        }
        return handle(id, tenantId, handledBy, application -> application
                .setStatus(STATUS_REJECTED)
                .setRejectReason(dto.getRejectReason().trim()));
    }

    private boolean handle(Long id, Long tenantId, Long handledBy,
                           java.util.function.UnaryOperator<InvoiceApplication> action) {
        if (id == null || tenantId == null || tenantId <= 0 || handledBy == null) {
            throw new BizException("发票申请处理参数不完整");
        }
        Long previousTenant = TenantContext.getTenant();
        boolean switched = !Objects.equals(previousTenant, tenantId);
        if (switched) {
            TenantContext.setTenant(tenantId);
        }
        try {
            InvoiceApplication application = invoiceMapper.selectOne(new LambdaQueryWrapper<InvoiceApplication>()
                    .eq(InvoiceApplication::getId, id)
                    .eq(InvoiceApplication::getTenantId, tenantId)
                    .last("limit 1 for update"));
            if (application == null) {
                throw new BizException("发票申请不存在");
            }
            if (!Objects.equals(application.getStatus(), STATUS_PENDING)) {
                throw new BizException("该申请已处理");
            }
            action.apply(application)
                    .setHandledTime(LocalDateTime.now())
                    .setHandledBy(handledBy);
            return invoiceMapper.updateById(application) > 0;
        } finally {
            restoreTenant(switched, previousTenant);
        }
    }

    private <T> PageDTO<InvoiceApplicationVO> toPageDTO(long total, long pages, List<InvoiceApplication> rows) {
        List<InvoiceApplicationVO> list = new ArrayList<>();
        for (InvoiceApplication row : rows) {
            list.add(toVO(row));
        }
        return new PageDTO<>(total, pages, list);
    }

    private InvoiceApplicationVO toVO(InvoiceApplication application) {
        InvoiceApplicationVO vo = new InvoiceApplicationVO();
        BeanUtils.copyProperties(application, vo);
        Tenant tenant = application.getTenantId() == null ? null : tenantMapper.selectById(application.getTenantId());
        if (tenant != null) {
            vo.setTenantName(tenant.getName());
        }
        return vo;
    }

    private String trimToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private boolean isSafeDownloadUrl(String value) {
        try {
            URI uri = URI.create(value);
            if (!uri.isAbsolute()) {
                return value.startsWith("/") && !value.startsWith("//");
            }
            return "http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme());
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private Long requireTenant() {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId <= 0) {
            throw new BizException("缺少企业上下文");
        }
        return tenantId;
    }

    private void restoreTenant(boolean switched, Long previousTenant) {
        if (!switched) {
            return;
        }
        if (previousTenant == null) {
            TenantContext.removeTenant();
        } else {
            TenantContext.setTenant(previousTenant);
        }
    }
}
