package com.saas.platform.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.UserContext;
import com.saas.platform.domain.dto.PlatformAuditIngestDTO;
import com.saas.platform.domain.po.PlatformAuditLog;
import com.saas.platform.mapper.PlatformAuditLogMapper;
import com.saas.platform.service.PlatformAuditLogService;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/** 平台关键操作审计服务实现。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlatformAuditLogServiceImpl implements PlatformAuditLogService {

    private final PlatformAuditLogMapper auditLogMapper;

    /** 先落审计记录，再执行跨服务写操作，记录成功或失败结果。 */
    @Override
    public <T> R<T> execute(String action, String resourceType, String resourceId, Long tenantId,
                            String operatorRole, String summary, java.util.function.Supplier<R<T>> operation) {
        Long operatorId = UserContext.getUser();
        if (operatorId == null) {
            throw new BizException(401, "请先登录");
        }

        Long logId = IdWorker.getId();
        PlatformAuditLog record = new PlatformAuditLog()
                .setId(logId)
                .setTenantId(tenantId)
                .setOperatorId(operatorId)
                .setOperatorRole(StringUtils.hasText(operatorRole) ? limit(operatorRole, 32) : "UNKNOWN")
                .setAction(limit(action, 100))
                .setResourceType(limit(resourceType, 64))
                .setResourceId(limit(resourceId, 128))
                .setStatus(0)
                .setSummary(limit(summary, 500))
                .setCreateTime(LocalDateTime.now())
                .setUpdateTime(LocalDateTime.now())
                .setDeleted(0);
        auditLogMapper.insertAudit(record);

        try {
            R<T> response = operation.get();
            finishQuietly(logId, isSuccessful(response) ? 1 : 2);
            return response;
        } catch (RuntimeException | Error ex) {
            finishQuietly(logId, 2);
            throw ex;
        }
    }

    @Override
    public PageDTO<PlatformAuditLog> page(PageQuery query, Long tenantId, Long operatorId,
                                          String action, String resourceId) {
        int pageNo = query == null || query.getPageNo() == null || query.getPageNo() < 1
                ? 1 : query.getPageNo();
        int pageSize = query == null || query.getPageSize() == null || query.getPageSize() < 1
                ? 20 : Math.min(query.getPageSize(), 100);
        IPage<PlatformAuditLog> page = auditLogMapper.selectAuditPage(
                new Page<>(pageNo, pageSize), tenantId, operatorId,
                StringUtils.hasText(action) ? action.trim() : null,
                StringUtils.hasText(resourceId) ? resourceId.trim() : null);
        return new PageDTO<>(page.getTotal(), page.getPages(), page.getRecords());
    }

    @Override
    public boolean recordBusinessMutation(PlatformAuditIngestDTO event) {
        if (event == null || event.getTenantId() == null || event.getTenantId() <= 0
                || event.getOperatorId() == null || event.getOperatorId() <= 0
                || !StringUtils.hasText(event.getAction())
                || !StringUtils.hasText(event.getResourceType())
                || (event.getStatus() == null || (event.getStatus() != 1 && event.getStatus() != 2))) {
            throw new BizException(400, "审计信息不完整");
        }

        PlatformAuditLog record = new PlatformAuditLog()
                .setId(IdWorker.getId())
                .setTenantId(event.getTenantId())
                .setOperatorId(event.getOperatorId())
                .setOperatorRole(limit(StringUtils.hasText(event.getOperatorRole())
                        ? event.getOperatorRole() : "TENANT_USER", 32))
                .setAction(limit(event.getAction(), 100))
                .setResourceType(limit(event.getResourceType(), 64))
                .setResourceId(limit(event.getResourceId(), 128))
                .setStatus(event.getStatus())
                .setSummary(limit(event.getSummary(), 500))
                .setCreateTime(LocalDateTime.now())
                .setUpdateTime(LocalDateTime.now())
                .setDeleted(0);
        return auditLogMapper.insertAudit(record) == 1;
    }

    private boolean isSuccessful(R<?> response) {
        if (response == null || response.getCode() != 200) {
            return false;
        }
        Object data = response.getData();
        if (data instanceof Boolean) {
            return (Boolean) data;
        }
        if (data instanceof Number) {
            return ((Number) data).longValue() > 0;
        }
        return true;
    }

    private void finishQuietly(Long id, int status) {
        try {
            auditLogMapper.updateAuditStatus(id, status);
        } catch (RuntimeException ex) {
            // 保留初始的“处理中”记录，避免审计写失败掩盖已经完成的跨服务操作。
            log.warn("更新平台审计记录状态失败，记录 ID={}", id);
        }
    }

    private String limit(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String normalized = value.replace('\r', ' ').replace('\n', ' ').trim();
        return normalized.length() <= maxLength ? normalized : normalized.substring(0, maxLength);
    }
}
