package com.saas.api.client;

import com.saas.api.dto.promotion.PlatformExchangeCodeBatchDTO;
import com.saas.api.dto.promotion.PlatformExchangeCodeDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 平台运营服务调用营销服务的兑换码管理接口。
 */
@FeignClient(contextId = "platformExchangeCode", value = "saas-promotion-service")
public interface PlatformExchangeCodeClient {

    /** 平台批量生成兑换码。 */
    @PostMapping("/internal/platform/exchange-codes/batch")
    R<List<String>> createBatch(@RequestBody PlatformExchangeCodeBatchDTO dto);

    /** 平台分页查询兑换码。 */
    @GetMapping("/internal/platform/exchange-codes/page")
    R<PageDTO<PlatformExchangeCodeDTO>> pageCodes(
            @RequestParam("pageNo") Integer pageNo,
            @RequestParam("pageSize") Integer pageSize,
            @RequestParam(value = "status", required = false) Integer status);
}
