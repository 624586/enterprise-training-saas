package com.saas.promotion.controller;

import com.saas.api.dto.promotion.PlatformExchangeCodeDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.promotion.domain.dto.ExchangeCodeBatchDTO;
import com.saas.promotion.service.IExchangeCodeService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 平台兑换码内部接口，仅由平台运营服务通过 Feign 调用。
 */
@Api(tags = "平台兑换码内部接口")
@RestController
@RequestMapping("/internal/platform/exchange-codes")
@RequiredArgsConstructor
public class InternalPlatformExchangeCodeController {

    private final IExchangeCodeService exchangeCodeService;

    @ApiOperation("批量生成平台兑换码")
    @PostMapping("/batch")
    public R<List<String>> createBatch(@Valid @RequestBody ExchangeCodeBatchDTO dto) {
        return R.ok(exchangeCodeService.createPlatformBatch(dto));
    }

    @ApiOperation("分页查询平台兑换码")
    @GetMapping("/page")
    public R<PageDTO<PlatformExchangeCodeDTO>> page(PageQuery query,
                                                    @RequestParam(value = "status", required = false) Integer status) {
        return R.ok(exchangeCodeService.pagePlatformCodes(query, status));
    }
}
