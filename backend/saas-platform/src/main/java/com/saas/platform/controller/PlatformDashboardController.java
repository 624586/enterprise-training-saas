package com.saas.platform.controller;

import com.saas.common.domain.R;
import com.saas.platform.domain.vo.PlatformDashboardVO;
import com.saas.platform.service.impl.PlatformDashboardService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台经营看板接口。
 */
@Api(tags = "平台经营看板")
@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class PlatformDashboardController {

    private final PlatformDashboardService dashboardService;

    @ApiOperation("平台经营看板")
    @GetMapping
    public R<PlatformDashboardVO> dashboard() {
        return R.ok(dashboardService.dashboard());
    }
}
