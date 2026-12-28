package com.saas.tenant.controller;

import com.saas.api.dto.plan.PlanDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.tenant.domain.dto.PlanFormDTO;
import com.saas.tenant.service.IPlanService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 套餐管理接口：套餐的增改查与启停。
 */
@Api(tags = "套餐管理")
@RestController
@RequestMapping("/plans")
@RequiredArgsConstructor
public class PlanController {

    private final IPlanService planService;

    @ApiOperation("创建套餐")
    @PostMapping
    public R<Long> create(@Valid @RequestBody PlanFormDTO dto) {
        return R.ok(planService.createPlan(dto));
    }

    @ApiOperation("默认套餐")
    @GetMapping("/internal/default")
    public R<Long> defaultPlan() {
        return R.ok(planService.defaultPlanId());
    }

    @ApiOperation("分页查询套餐")
    @GetMapping("/page")
    public R<PageDTO<PlanDTO>> page(PageQuery query,
                                    @RequestParam(value = "status", required = false) Integer status) {
        return R.ok(planService.pagePlans(query, status));
    }

    @ApiOperation("查询套餐详情")
    @GetMapping("/{id}")
    public R<PlanDTO> detail(@PathVariable("id") Long id) {
        return R.ok(planService.getPlan(id));
    }

    @ApiOperation("编辑套餐")
    @PutMapping("/{id}")
    public R<Boolean> update(@PathVariable("id") Long id, @Valid @RequestBody PlanFormDTO dto) {
        return R.ok(planService.updatePlan(id, dto));
    }

    @ApiOperation("启用或停用套餐")
    @PutMapping("/{id}/status")
    public R<Boolean> updateStatus(@PathVariable("id") Long id, @RequestParam("status") Integer status) {
        return R.ok(planService.updateStatus(id, status));
    }
}
