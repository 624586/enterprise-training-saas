package com.saas.api.client;

import com.saas.api.dto.learning.TenantPointsSummaryDTO;
import com.saas.common.domain.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 企业积分 Feign 客户端，调用 saas-learning-service。
 */
@FeignClient(contextId = "points", value = "saas-learning-service")
public interface PointsClient {

    /** 获取单个企业积分总数。 */
    @GetMapping("/points/internal/tenant-total")
    R<Long> tenantTotal(@RequestParam("tenantId") Long tenantId);

    /** 按企业 ID 批量获取积分总数。 */
    @GetMapping("/points/internal/tenant-totals")
    R<List<TenantPointsSummaryDTO>> tenantTotals(@RequestParam("tenantIds") List<Long> tenantIds);
}
