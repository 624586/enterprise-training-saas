package com.saas.data.controller;

import com.saas.common.domain.R;
import com.saas.data.domain.vo.TenantDashboardVO;
import com.saas.data.service.IDataStatService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 企业数据看板接口。
 */
@Api(tags = "企业数据看板")
@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final IDataStatService dataStatService;

    @ApiOperation("企业学习看板")
    @GetMapping("/tenant")
    public R<TenantDashboardVO> tenantDashboard(
            @RequestParam(value = "recentDays", required = false) Integer recentDays) {
        return R.ok(dataStatService.dashboard(recentDays));
    }
}