package com.saas.learning.service.impl;

import com.saas.api.dto.learning.TenantPointsSummaryDTO;
import com.saas.api.client.PromotionClient;
import com.saas.api.dto.promotion.PointsRewardIssueDTO;
import com.saas.common.domain.R;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.learning.domain.po.PointsRecord;
import com.saas.learning.mapper.PointsRecordMapper;
import com.saas.learning.service.IPointsService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.List;

/**
 * 企业学习积分业务实现。
 * 每个课表项完成后写入一条固定 1 分的流水，并用唯一来源保证只计一次。
 */
@Service
@RequiredArgsConstructor
public class PointsServiceImpl implements IPointsService {

    /** 每个课表项完成的积分流水类型。 */
    private static final int TYPE_LESSON_COMPLETED = 5;

    private static final Logger log = LoggerFactory.getLogger(PointsServiceImpl.class);

    private final PointsRecordMapper recordMapper;
    private final PromotionClient promotionClient;

    @Override
    @Transactional
    public boolean addLessonCompletionPoints(Long tenantId, Long userId, Long lessonId) {
        if (tenantId == null || tenantId <= 0 || userId == null || lessonId == null) {
            return false;
        }

        Long previousTenant = TenantContext.getTenant();
        boolean switched = !tenantId.equals(previousTenant);
        if (switched) {
            TenantContext.setTenant(tenantId);
        }
        try {
            PointsRecord record = new PointsRecord()
                    .setTenantId(tenantId)
                    .setUserId(userId)
                    .setType(TYPE_LESSON_COMPLETED)
                    .setSourceId(lessonId)
                    .setPoints(1)
                    .setDescription("完成学习任务");
            boolean inserted;
            try {
                inserted = recordMapper.insert(record) > 0;
            } catch (DuplicateKeyException duplicate) {
                // 同一员工对同一课表项重复完成时，唯一索引阻止重复入账。
                inserted = false;
            }
            Long currentPoints = recordMapper.sumLessonCompletionPoints(tenantId, TYPE_LESSON_COMPLETED);
            scheduleCouponRewardCheck(tenantId, currentPoints == null ? 0L : currentPoints);
            return inserted;
        } finally {
            if (switched) {
                if (previousTenant == null) {
                    TenantContext.removeTenant();
                } else {
                    TenantContext.setTenant(previousTenant);
                }
            }
        }
    }

    @Override
    public Long tenantTotalPoints(Long tenantId) {
        if (tenantId == null || tenantId <= 0) {
            throw new BizException("缺少企业上下文");
        }
        Long total = recordMapper.sumLessonCompletionPoints(tenantId, TYPE_LESSON_COMPLETED);
        return total == null ? 0L : total;
    }

    @Override
    public List<TenantPointsSummaryDTO> tenantPoints(List<Long> tenantIds) {
        if (tenantIds == null || tenantIds.isEmpty()) {
            return Collections.emptyList();
        }
        return recordMapper.sumLessonCompletionPointsByTenants(tenantIds, TYPE_LESSON_COMPLETED);
    }

    /**
     * 在积分事务提交后检查订阅券档位。远程服务短暂不可用时不影响员工学习，
     * 下一次完成学习任务会再次触发幂等检查。
     */
    private void scheduleCouponRewardCheck(Long tenantId, Long totalPoints) {
        Runnable issueRewards = () -> {
            try {
                PointsRewardIssueDTO dto = new PointsRewardIssueDTO();
                dto.setTenantId(tenantId);
                dto.setTotalPoints(totalPoints);
                R<Integer> result = promotionClient.issuePointsRewards(dto);
                if (result == null || result.getCode() != 200) {
                    log.warn("企业积分订阅券发放请求未成功，tenantId={}, totalPoints={}, message={}",
                            tenantId, totalPoints, result == null ? "无服务响应" : result.getMsg());
                }
            } catch (Exception ex) {
                log.warn("企业积分订阅券发放请求失败，tenantId={}, totalPoints={}, message={}",
                        tenantId, totalPoints, ex.getMessage());
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    issueRewards.run();
                }
            });
        } else {
            issueRewards.run();
        }
    }
}
