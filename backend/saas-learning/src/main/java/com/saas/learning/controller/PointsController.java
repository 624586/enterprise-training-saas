package com.saas.learning.controller;

import com.saas.api.dto.learning.TenantPointsSummaryDTO;
import com.saas.common.domain.R;
import com.saas.learning.service.IPointsService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 企业积分内部接口。员工个人积分和排行榜接口已移除。
 */
@Api(tags = "企业积分")
@RestController
@RequestMapping("/points")
@RequiredArgsConstructor
public class PointsController {

    private final IPointsService pointsService;

    /** 企业管理员看板汇总；该接口仅供服务间调用，不经网关开放。 */
    @ApiOperation("企业积分总数（内部）")
    @GetMapping("/internal/tenant-total")
    public R<Long> tenantTotal(@RequestParam("tenantId") Long tenantId) {
        return R.ok(pointsService.tenantTotalPoints(tenantId));
    }

    /** 平台管理员按企业分页读取总积分；该接口仅供平台服务调用。 */
    @ApiOperation("批量企业积分总数（内部）")
    @GetMapping("/internal/tenant-totals")
    public R<List<TenantPointsSummaryDTO>> tenantTotals(@RequestParam("tenantIds") List<Long> tenantIds) {
        return R.ok(pointsService.tenantPoints(tenantIds));
    }
}
