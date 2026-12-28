package com.saas.promotion.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.api.dto.promotion.PlatformExchangeCodeDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.promotion.domain.dto.ExchangeCodeBatchDTO;
import com.saas.promotion.domain.po.ExchangeCode;

import java.util.List;

/**
 * 兑换码业务接口。
 */
public interface IExchangeCodeService extends IService<ExchangeCode> {
    List<String> createPlatformBatch(ExchangeCodeBatchDTO dto);
    Long redeem(String code);
    PageDTO<PlatformExchangeCodeDTO> pagePlatformCodes(PageQuery query, Integer status);
}
