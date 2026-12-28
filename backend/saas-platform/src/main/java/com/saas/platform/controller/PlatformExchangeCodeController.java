package com.saas.platform.controller;

import com.saas.api.client.PlatformExchangeCodeClient;
import com.saas.api.dto.promotion.PlatformExchangeCodeBatchDTO;
import com.saas.api.dto.promotion.PlatformExchangeCodeDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.platform.service.PlatformAuditLogService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 平台系统管理员的兑换码管理接口。
 */
@Api(tags = "平台兑换码")
@RestController
@RequestMapping("/exchange-codes")
@RequiredArgsConstructor
public class PlatformExchangeCodeController {

    private final PlatformExchangeCodeClient exchangeCodeClient;
    private final PlatformAuditLogService auditLogService;

    @ApiOperation("平台批量生成兑换码")
    @PostMapping("/batch")
    public R<List<String>> createBatch(@RequestBody PlatformExchangeCodeBatchDTO dto,
                                       @RequestHeader(value = "platform-role", required = false) String platformRole) {
        String targetId = dto.getTargetId() == null ? null : String.valueOf(dto.getTargetId());
        return auditLogService.execute("exchange_code.batch.create", "exchange_code", targetId,
                dto.getTargetId(), platformRole,
                "批量生成 " + (dto.getCount() == null ? 0 : dto.getCount()) + " 个兑换码",
                () -> exchangeCodeClient.createBatch(dto));
    }

    @ApiOperation("平台分页查询兑换码")
    @GetMapping("/page")
    public R<PageDTO<PlatformExchangeCodeDTO>> page(PageQuery query,
                                                    @RequestParam(value = "status", required = false) Integer status) {
        return exchangeCodeClient.pageCodes(query.getPageNo(), query.getPageSize(), status);
    }
}
