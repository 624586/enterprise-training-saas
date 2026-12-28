package com.saas.pay.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.pay.domain.dto.MockCallbackDTO;
import com.saas.pay.domain.dto.PrepayDTO;
import com.saas.pay.domain.dto.RefundApplyDTO;
import com.saas.pay.domain.dto.RefundAuditDTO;
import com.saas.pay.domain.po.PayRecord;
import com.saas.pay.domain.vo.PrepayVO;
import com.saas.pay.domain.vo.RefundVO;

/**
 * 支付业务接口。
 */
public interface IPayService extends IService<PayRecord> {

    PrepayVO prepay(PrepayDTO dto);

    PrepayVO mockCallback(MockCallbackDTO dto);

    Long applyRefund(RefundApplyDTO dto);

    boolean auditRefund(Long refundId, RefundAuditDTO dto);

    PageDTO<RefundVO> pageRefunds(PageQuery query);
}