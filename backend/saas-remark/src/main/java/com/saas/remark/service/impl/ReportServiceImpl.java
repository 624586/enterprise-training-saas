package com.saas.remark.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.remark.domain.dto.ReportAuditDTO;
import com.saas.remark.domain.dto.ReportFormDTO;
import com.saas.remark.domain.po.Report;
import com.saas.remark.domain.vo.ReportVO;
import com.saas.remark.mapper.ReportMapper;
import com.saas.remark.service.IReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 举报业务实现。
 * <p>举报状态：0待处理 1已处理 2驳回。同一用户对同一内容只能有一条待处理举报，
 * 审核结果只能是“已处理”或“驳回”。</p>
 */
@Service
@RequiredArgsConstructor
public class ReportServiceImpl extends ServiceImpl<ReportMapper, Report> implements IReportService {

    /** 举报状态 */
    private static final int STATUS_PENDING = 0;
    private static final int STATUS_PROCESSED = 1;
    private static final int STATUS_REJECTED = 2;

    @Override
    @Transactional
    public Long submit(ReportFormDTO dto) {
        Long tenantId = requireTenant();
        Long userId = requireUser();
        if (hasPendingReport(tenantId, userId, dto)) {
            throw new BizException("该内容已有待处理举报");
        }

        Report report = new Report()
                .setTenantId(tenantId)
                .setBizType(dto.getBizType().trim())
                .setBizId(dto.getBizId())
                .setUserId(userId)
                .setReason(dto.getReason().trim())
                .setStatus(STATUS_PENDING);
        save(report);
        return report.getId();
    }

    private boolean hasPendingReport(Long tenantId, Long userId, ReportFormDTO dto) {
        long count = lambdaQuery()
                .eq(Report::getTenantId, tenantId)
                .eq(Report::getUserId, userId)
                .eq(Report::getBizType, dto.getBizType())
                .eq(Report::getBizId, dto.getBizId())
                .eq(Report::getStatus, STATUS_PENDING)
                .count();
        return count > 0;
    }

    /** 分页查询举报，status 为空时查询全部。 */
    @Override
    public PageDTO<ReportVO> pageReports(Integer status, PageQuery query) {
        PageQuery condition = query == null ? new PageQuery() : query;
        Page<Report> page = lambdaQuery()
                .eq(status != null, Report::getStatus, status)
                .orderByDesc(Report::getCreateTime)
                .page(new Page<>(condition.getPageNo(), condition.getPageSize()));

        List<ReportVO> list = new ArrayList<>();
        for (Report report : page.getRecords()) {
            ReportVO vo = new ReportVO();
            BeanUtils.copyProperties(report, vo);
            list.add(vo);
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    @Override
    @Transactional
    public boolean audit(Long id, ReportAuditDTO dto) {
        if (!isAuditResult(dto.getStatus())) {
            throw new BizException("审核状态仅支持 1已处理、2驳回");
        }
        Report report = getById(id);
        if (report == null) {
            throw new BizException("举报不存在");
        }
        report.setStatus(dto.getStatus());
        return updateById(report);
    }

    /** 审核结果只能是“已处理”或“驳回”，待处理不能作为审核结果。 */
    private boolean isAuditResult(Integer status) {
        return Objects.equals(status, STATUS_PROCESSED) || Objects.equals(status, STATUS_REJECTED);
    }

    private Long requireTenant() {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        return tenantId;
    }

    private Long requireUser() {
        Long userId = UserContext.getUser();
        if (userId == null) {
            throw new BizException(401, "请先登录");
        }
        return userId;
    }
}
