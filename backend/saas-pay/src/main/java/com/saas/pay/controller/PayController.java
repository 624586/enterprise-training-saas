package com.saas.pay.controller;

import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.pay.domain.dto.MockCallbackDTO;
import com.saas.pay.domain.dto.PrepayDTO;
import com.saas.pay.domain.dto.RefundApplyDTO;
import com.saas.pay.domain.dto.RefundAuditDTO;
import com.saas.pay.domain.vo.PrepayVO;
import com.saas.pay.domain.vo.RefundVO;
import com.saas.pay.service.IPayService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

/**
 * 支付与退款接口。
 */
@Api(tags = "支付与退款")
@RestController
@RequestMapping("/pay")
@RequiredArgsConstructor
public class PayController {

    private final IPayService payService;

    @ApiOperation("预支付")
    @PostMapping("/prepay")
    public R<PrepayVO> prepay(@Valid @RequestBody PrepayDTO dto) {
        return R.ok(payService.prepay(dto));
    }

    @ApiOperation("模拟支付回调")
    @PostMapping("/mock/callback")
    public R<PrepayVO> mockCallback(@Valid @RequestBody MockCallbackDTO dto) {
        return R.ok(payService.mockCallback(dto));
    }

    @ApiOperation("申请退款")
    @PostMapping("/refund")
    public R<Long> applyRefund(@Valid @RequestBody RefundApplyDTO dto) {
        return R.ok(payService.applyRefund(dto));
    }

    @ApiOperation("审核退款")
    @PutMapping("/refund/{id}/audit")
    public R<Boolean> auditRefund(@PathVariable("id") Long id,
                                  @Valid @RequestBody RefundAuditDTO dto) {
        return R.ok(payService.auditRefund(id, dto));
    }

    @ApiOperation("分页查询退款申请")
    @GetMapping("/refund/page")
    public R<PageDTO<RefundVO>> pageRefunds(PageQuery query) {
        return R.ok(payService.pageRefunds(query));
    }
}