package com.saas.promotion.controller;

import com.saas.common.domain.R;
import com.saas.promotion.domain.dto.RedeemCodeDTO;
import com.saas.promotion.service.IExchangeCodeService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 企业管理员兑换平台发行的兑换码。
 */
@Api(tags = "兑换码")
@RestController
@RequestMapping("/exchange-codes")
@RequiredArgsConstructor
public class ExchangeCodeController {

    private final IExchangeCodeService exchangeCodeService;

    /** 核销成功后返回兑换码关联的目标 ID。 */
    @ApiOperation("企业管理员核销兑换码")
    @PostMapping("/redeem")
    public R<Long> redeem(@Valid @RequestBody RedeemCodeDTO dto) {
        return R.ok(exchangeCodeService.redeem(dto.getCode()));
    }
}
