package com.saas.pay.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.client.TradeClient;
import com.saas.api.dto.trade.OrderPayInfoDTO;
import com.saas.api.dto.trade.PaymentCallbackDTO;
import com.saas.api.dto.trade.RefundCallbackDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.pay.domain.dto.MockCallbackDTO;
import com.saas.pay.domain.dto.PrepayDTO;
import com.saas.pay.domain.dto.RefundApplyDTO;
import com.saas.pay.domain.dto.RefundAuditDTO;
import com.saas.pay.domain.event.PayOutboxCreatedEvent;
import com.saas.pay.domain.po.PayRecord;
import com.saas.pay.domain.po.Refund;
import com.saas.pay.domain.vo.PrepayVO;
import com.saas.pay.domain.vo.RefundVO;
import com.saas.pay.mapper.PayRecordMapper;
import com.saas.pay.mapper.RefundMapper;
import com.saas.pay.service.IPayService;
import com.saas.pay.service.IPayOutboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 支付业务实现：预支付、模拟回调、退款申请与审核。
 * <p>支付记录状态：0待支付 1已支付。退款状态：0待审核 2已驳回 3已完成。
 * 支付与退款状态变更和本地消息表在同一事务提交，由 Outbox 重试通知交易服务。</p>
 */
@Service
@RequiredArgsConstructor
public class PayServiceImpl extends ServiceImpl<PayRecordMapper, PayRecord> implements IPayService {

    /** 支付记录状态 */
    private static final int PAY_PENDING = 0;
    private static final int PAY_SUCCESS = 1;

    /** 退款状态 */
    private static final int REFUND_APPLY = 0;
    /** 订单状态：1待支付（与交易服务保持一致） */
    private static final int ORDER_STATUS_PENDING = 1;

    /** 未指定渠道时使用的模拟渠道 */
    private static final String DEFAULT_CHANNEL = "mock";

    private final RefundMapper refundMapper;
    private final TradeClient tradeClient;
    private final IPayOutboxService payOutboxService;
    private final ApplicationEventPublisher eventPublisher;

    // ==================== 预支付 ====================

    /**
     * 预支付：为订单创建或复用一条待支付记录。
     * 订单必须属于当前企业，且处于待支付状态。同一订单同一渠道只保留一条未完成记录。
     */
    @Override
    @Transactional
    public PrepayVO prepay(PrepayDTO dto) {
        Long tenantId = requireTenant();
        OrderPayInfoDTO order = requiredData(tradeClient.payInfo(dto.getOrderId()), "订单不存在");
        if (!Objects.equals(tenantId, order.getTenantId())) {
            throw new BizException("订单不属于当前企业");
        }
        if (!Objects.equals(order.getStatus(), ORDER_STATUS_PENDING)) {
            throw new BizException("订单当前状态不可支付");
        }

        String channel = resolveChannel(dto.getChannel());
        PayRecord record = findPendingRecord(tenantId, order.getOrderId(), channel);
        if (record == null) {
            record = new PayRecord()
                    .setTenantId(tenantId)
                    .setOrderId(order.getOrderId())
                    .setAmount(order.getAmount())
                    .setChannel(channel)
                    .setStatus(PAY_PENDING)
                    .setTradeNo(generateTradeNo());
            save(record);
        }
        return toPrepayVO(record);
    }

    private String resolveChannel(String channel) {
        if (channel == null || channel.trim().isEmpty()) {
            return DEFAULT_CHANNEL;
        }
        return channel.trim();
    }

    /** 查找同一订单、同一渠道下最新的待支付记录。 */
    private PayRecord findPendingRecord(Long tenantId, Long orderId, String channel) {
        return lambdaQuery()
                .eq(PayRecord::getTenantId, tenantId)
                .eq(PayRecord::getOrderId, orderId)
                .eq(PayRecord::getChannel, channel)
                .eq(PayRecord::getStatus, PAY_PENDING)
                .orderByDesc(PayRecord::getCreateTime)
                .last("limit 1")
                .one();
    }

    // ==================== 模拟支付回调 ====================

    /**
     * 模拟支付成功：原子更新支付记录并写入本地 Outbox。
     * 已支付的记录直接返回，重复回调不会重复生成消息。
     */
    @Override
    @Transactional
    public PrepayVO mockCallback(MockCallbackDTO dto) {
        Long tenantId = requireTenant();
        PayRecord record = lambdaQuery()
                .eq(PayRecord::getTenantId, tenantId)
                .eq(PayRecord::getTradeNo, dto.getTradeNo())
                .one();
        if (record == null) {
            throw new BizException("支付记录不存在");
        }
        if (Objects.equals(record.getStatus(), PAY_SUCCESS)) {
            return toPrepayVO(record);
        }
        if (!Objects.equals(record.getStatus(), PAY_PENDING)) {
            throw new BizException("支付记录状态异常");
        }

        PaymentCallbackDTO callback = new PaymentCallbackDTO();
        callback.setOrderId(record.getOrderId());
        callback.setAmount(record.getAmount());
        callback.setTradeNo(record.getTradeNo());
        callback.setChannel(record.getChannel());
        LocalDateTime payTime = LocalDateTime.now();
        int changed = baseMapper.markPaidIfPending(record.getId(), tenantId, payTime);
        if (changed == 0) {
            PayRecord latest = baseMapper.selectById(record.getId());
            if (latest != null && Objects.equals(latest.getStatus(), PAY_SUCCESS)) {
                return toPrepayVO(latest);
            }
            throw new BizException("支付记录状态已变化，请刷新后重试");
        }

        record.setStatus(PAY_SUCCESS).setPayTime(payTime);
        Long messageId = payOutboxService.enqueuePayment(tenantId, record.getId(), callback);
        eventPublisher.publishEvent(new PayOutboxCreatedEvent(messageId));
        return toPrepayVO(record);
    }

    // ==================== 退款 ====================

    /**
     * 申请退款。订单必须存在一条已支付记录，且退款金额不能超过支付金额。
     * 申请只是登记，需要平台或企业管理员审核后才会真正退款。
     */
    @Override
    @Transactional
    public Long applyRefund(RefundApplyDTO dto) {
        Long tenantId = requireTenant();
        PayRecord paidRecord = lambdaQuery()
                .eq(PayRecord::getTenantId, tenantId)
                .eq(PayRecord::getOrderId, dto.getOrderId())
                .eq(PayRecord::getStatus, PAY_SUCCESS)
                .orderByDesc(PayRecord::getPayTime)
                .last("limit 1")
                .one();
        if (paidRecord == null) {
            throw new BizException("未找到成功支付记录");
        }
        if (dto.getAmount().compareTo(paidRecord.getAmount()) > 0) {
            throw new BizException("退款金额不能超过支付金额");
        }

        Refund refund = new Refund()
                .setTenantId(tenantId)
                .setOrderId(dto.getOrderId())
                .setAmount(dto.getAmount())
                .setReason(dto.getReason())
                .setStatus(REFUND_APPLY);
        refundMapper.insert(refund);
        return refund.getId();
    }

    /**
     * 审核退款。
     * <ul>
     *   <li>只有待审核的申请可以处理；</li>
     *   <li>驳回：状态置为已驳回，不调用交易服务；</li>
     *   <li>通过：写入本地 Outbox；交易服务确认后才置为已完成。</li>
     * </ul>
     */
    @Override
    @Transactional
    public boolean auditRefund(Long refundId, RefundAuditDTO dto) {
        Long tenantId = requireTenant();
        Refund refund = requireRefund(tenantId, refundId);
        if (!Objects.equals(refund.getStatus(), REFUND_APPLY)) {
            throw new BizException("退款申请已处理");
        }

        if (!Boolean.TRUE.equals(dto.getApproved())) {
            return refundMapper.rejectIfPending(refundId, tenantId, LocalDateTime.now()) > 0;
        }

        RefundCallbackDTO callback = new RefundCallbackDTO();
        callback.setOrderId(refund.getOrderId());
        callback.setAmount(refund.getAmount());
        callback.setReason(refund.getReason());
        if (refundMapper.approveIfPending(refundId, tenantId, LocalDateTime.now()) <= 0) {
            throw new BizException("退款申请状态更新失败");
        }
        Long messageId = payOutboxService.enqueueRefund(tenantId, refund.getId(), callback);
        eventPublisher.publishEvent(new PayOutboxCreatedEvent(messageId));
        return true;
    }

    private Refund requireRefund(Long tenantId, Long refundId) {
        Refund refund = refundMapper.selectOne(new LambdaQueryWrapper<Refund>()
                .eq(Refund::getTenantId, tenantId)
                .eq(Refund::getId, refundId)
                .last("limit 1"));
        if (refund == null) {
            throw new BizException("退款申请不存在");
        }
        return refund;
    }

    @Override
    public PageDTO<RefundVO> pageRefunds(PageQuery query) {
        Long tenantId = requireTenant();
        PageQuery condition = query == null ? new PageQuery() : query;
        Page<Refund> page = refundMapper.selectPage(new Page<>(condition.getPageNo(), condition.getPageSize()),
                new LambdaQueryWrapper<Refund>()
                        .eq(Refund::getTenantId, tenantId)
                        .orderByDesc(Refund::getCreateTime));

        List<RefundVO> list = new ArrayList<>();
        for (Refund refund : page.getRecords()) {
            RefundVO vo = new RefundVO();
            BeanUtils.copyProperties(refund, vo);
            list.add(vo);
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    // ==================== 工具方法 ====================

    private PrepayVO toPrepayVO(PayRecord record) {
        PrepayVO vo = new PrepayVO();
        vo.setPayRecordId(record.getId());
        vo.setOrderId(record.getOrderId());
        vo.setAmount(record.getAmount());
        vo.setChannel(record.getChannel());
        vo.setTradeNo(record.getTradeNo());
        vo.setStatus(record.getStatus());
        return vo;
    }

    /** 生成模拟交易号：MOCK + 毫秒时间戳 + 6 位随机数。仅用于模拟渠道，不具备安全性要求。 */
    private String generateTradeNo() {
        int randomSuffix = ThreadLocalRandom.current().nextInt(1_000_000);
        return "MOCK" + System.currentTimeMillis() + String.format("%06d", randomSuffix);
    }

    /** 从远程响应中取数据；响应失败时使用远程返回的错误信息，无响应时使用默认信息。 */
    private <T> T requiredData(R<T> result, String message) {
        if (result == null || result.getCode() != 200 || result.getData() == null) {
            throw new BizException(result == null ? message : result.getMsg());
        }
        return result.getData();
    }

    private Long requireTenant() {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        return tenantId;
    }
}
