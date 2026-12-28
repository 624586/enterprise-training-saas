package com.saas.platform.service.impl;

import com.saas.api.client.TenantClient;
import com.saas.api.client.UserClient;
import com.saas.api.dto.platform.PlatformStatsDTO;
import com.saas.api.dto.platform.PlatformUserDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.platform.domain.vo.PlatformDashboardVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 平台经营看板：汇总企业经营数据与平台运营账号数量。
 * <p>企业经营数据来自租户服务，运营账号数来自用户服务，任一远程数据失败时对应指标留空，不影响其他指标。</p>
 */
@Service
@RequiredArgsConstructor
public class PlatformDashboardService {

    private final TenantClient tenantClient;
    private final UserClient userClient;
    public PlatformDashboardVO dashboard() {
        PlatformDashboardVO vo = new PlatformDashboardVO();
        applyTenantStats(vo);
        applyOperatorCount(vo);
        return vo;
    }

    private void applyTenantStats(PlatformDashboardVO vo) {
        R<PlatformStatsDTO> stats = tenantClient.platformStats();
        if (stats != null && stats.getCode() == 200) {
            vo.apply(stats.getData());
        }
    }

    /** 运营账号数：只需要分页结果中的总数，因此每页取 1 条。 */
    private void applyOperatorCount(PlatformDashboardVO vo) {
        R<PageDTO<PlatformUserDTO>> operators = userClient.platformUsers(1, 1, null);
        if (operators != null && operators.getCode() == 200 && operators.getData() != null) {
            vo.setPlatformOperatorCount(operators.getData().getTotal());
        }
    }
}
