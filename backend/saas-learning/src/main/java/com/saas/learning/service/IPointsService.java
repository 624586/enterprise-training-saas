package com.saas.learning.service;

import com.saas.api.dto.learning.TenantPointsSummaryDTO;

import java.util.List;

/**
 * 积分/成长业务接口。
 */
public interface IPointsService {

    boolean addLessonCompletionPoints(Long tenantId, Long userId, Long lessonId);

    Long tenantTotalPoints(Long tenantId);

    List<TenantPointsSummaryDTO> tenantPoints(List<Long> tenantIds);
}
