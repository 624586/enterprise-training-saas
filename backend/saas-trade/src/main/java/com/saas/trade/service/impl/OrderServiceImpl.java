package com.saas.trade.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.client.PlanClient;
import com.saas.api.client.PromotionClient;
import com.saas.api.client.SubscriptionClient;
import com.saas.api.dto.plan.ActivateAndBillDTO;
import com.saas.api.dto.plan.PlanDTO;
import com.saas.api.dto.plan.SeatPricingDTO;
import com.saas.api.dto.plan.SubscriptionDTO;
import com.saas.api.dto.plan.RefundBillDTO;
import com.saas.api.dto.promotion.CouponApplyDTO;
import com.saas.api.dto.promotion.CouponApplyResultDTO;
import com.saas.api.dto.promotion.CouponReleaseDTO;
import com.saas.api.dto.trade.OrderPayInfoDTO;
import com.saas.api.dto.trade.PaymentCallbackDTO;
import com.saas.api.dto.trade.RefundCallbackDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.trade.domain.dto.OrderFormDTO;
import com.saas.trade.domain.po.Order;
import com.saas.trade.domain.po.OrderDetail;
import com.saas.trade.domain.vo.OrderDetailVO;
import com.saas.trade.domain.vo.OrderVO;
import com.saas.trade.mapper.OrderDetailMapper;
import com.saas.trade.mapper.OrderMapper;
import com.saas.trade.service.IOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 订阅订单业务实现。
 * <p>订单状态流转：1待支付 -> 4已完成（支付回调，同时激活订阅并出账单）；
 * 1待支付 -> 3已取消；4已完成/2已支付 -> 5已退款（退款回调，释放优惠券并退账单）。</p>
 * <p>支付与退款回调可能被重复投递，因此两者都做了幂等处理：状态已到达目标态时直接返回成功。</p>
 */
@Service
@RequiredArgsConstructor
public class OrderServiceImpl extends ServiceImpl<OrderMapper, Order> implements IOrderService {

    /** 订单状态 */
    private static final int STATUS_PENDING = 1;
    private static final int STATUS_PAID = 2;
    private static final int STATUS_CANCELED = 3;
    private static final int STATUS_COMPLETED = 4;
    private static final int STATUS_REFUNDED = 5;

    /** 套餐状态：1启用 */
    private static final int PLAN_STATUS_ENABLED = 1;
    /** 套餐月数缺省时按 12 个月计算单价 */
    private static final int DEFAULT_PLAN_MONTHS = 12;
    private static final int CHANGE_TYPE_PURCHASE_OR_RENEWAL = 0;
    private static final int CHANGE_TYPE_SEAT_UPGRADE = 1;

    private final OrderDetailMapper detailMapper;
    private final PlanClient planClient;
    private final SubscriptionClient subscriptionClient;
    private final PromotionClient promotionClient;

    // ==================== 下单 ====================

    @Override
    @Transactional
    public Long createOrder(OrderFormDTO dto) {
        Long tenantId = requireTenant();
        Long userId = requireUser();

        Long planId = dto.getPlanId();
        if (planId == null) {
            planId = requiredData(planClient.defaultPlanId(), "平台尚未配置可用套餐");
        }
        PlanDTO plan = requiredData(planClient.getPlan(planId), "套餐不存在");
        if (!Objects.equals(plan.getStatus(), PLAN_STATUS_ENABLED)) {
            throw new BizException("套餐已停用");
        }

        // 按席位计价：席位单价由平台配置，订单金额随席位与月数实时计算
        SeatPricingDTO pricing = requiredData(planClient.seatPricing(), "席位计价未配置");
        if (dto.getSeats() < pricing.getMinSeats() || dto.getSeats() > pricing.getMaxSeats()) {
            throw new BizException("席位数需要在 " + pricing.getMinSeats() + "-" + pricing.getMaxSeats() + " 之间");
        }

        int months = dto.getMonths() == null ? plan.getMonths() : dto.getMonths();
        int changeType = CHANGE_TYPE_PURCHASE_OR_RENEWAL;
        Long subscriptionId = null;
        Integer previousSeats = null;
        String itemType = "subscription_plan";
        String itemName = plan.getName();
        BigDecimal totalAmount;

        SubscriptionDTO current = optionalCurrentSubscription(tenantId);
        LocalDateTime now = LocalDateTime.now();
        boolean active = current != null && Objects.equals(current.getStatus(), 1)
                && current.getEndTime() != null && current.getEndTime().isAfter(now);
        if (active && dto.getSeats() < current.getSeats()) {
            throw new BizException("减少席位请安排在当前订阅到期时生效");
        }
        if (active && dto.getSeats() > current.getSeats()) {
            changeType = CHANGE_TYPE_SEAT_UPGRADE;
            subscriptionId = current.getId();
            previousSeats = current.getSeats();
            months = 0;
            totalAmount = calculateProratedSeatUpgrade(pricing, dto.getSeats() - previousSeats,
                    now, current.getEndTime());
            itemType = "subscription_seat_upgrade";
            itemName = "订阅席位升级（" + previousSeats + " → " + dto.getSeats() + " 席）";
            if (current.getPlanId() != null) {
                plan = requiredData(planClient.getPlan(current.getPlanId()), "当前订阅套餐不存在");
            }
        } else {
            if (months < 1) {
                throw new BizException("购买月数至少为1");
            }
            totalAmount = calculateSeatAmount(pricing, dto.getSeats(), months);
        }
        BigDecimal discountAmount = calculateDiscount(dto, tenantId, userId, totalAmount);
        BigDecimal realAmount = totalAmount.subtract(discountAmount).setScale(2, RoundingMode.HALF_UP);

        Order order = new Order()
                .setTenantId(tenantId)
                .setUserId(userId)
                .setPlanId(plan.getId())
                .setSeats(dto.getSeats())
                .setMonths(months)
                .setChangeType(changeType)
                .setSubscriptionId(subscriptionId)
                .setPreviousSeats(previousSeats)
                .setUserCouponId(dto.getUserCouponId())
                .setTotalAmount(totalAmount)
                .setDiscountAmount(discountAmount)
                .setRealAmount(realAmount)
                .setStatus(STATUS_PENDING);
        save(order);

        detailMapper.insert(new OrderDetail()
                .setTenantId(tenantId)
                .setOrderId(order.getId())
                .setItemType(itemType)
                .setItemId(plan.getId())
                .setItemName(itemName)
                .setPrice(totalAmount));
        return order.getId();
    }

    /** 按席位计价：每人每年单价 × 席位数 × 月数 / 12。 */
    private BigDecimal calculateSeatAmount(SeatPricingDTO pricing, int seats, int months) {
        BigDecimal unitPrice = pricing.getUnitPricePerYear() == null ? BigDecimal.ZERO : pricing.getUnitPricePerYear();
        return unitPrice.multiply(BigDecimal.valueOf(seats))
                .multiply(BigDecimal.valueOf(months))
                .divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);
    }

    /** 增席补差价：按单价 × 增加席位 × 当前订阅剩余秒数 / 365 天折算。 */
    private BigDecimal calculateProratedSeatUpgrade(SeatPricingDTO pricing, int addedSeats,
                                                    LocalDateTime now, LocalDateTime endTime) {
        long remainingSeconds = Duration.between(now, endTime).getSeconds();
        if (remainingSeconds <= 0) {
            throw new BizException("当前订阅已到期，请重新购买席位");
        }
        BigDecimal unitPrice = pricing.getUnitPricePerYear() == null
                ? BigDecimal.ZERO : pricing.getUnitPricePerYear();
        return unitPrice.multiply(BigDecimal.valueOf(addedSeats))
                .multiply(BigDecimal.valueOf(remainingSeconds))
                .divide(BigDecimal.valueOf(365L * 24L * 60L * 60L), 2, RoundingMode.HALF_UP);
    }

    /**
     * 计算优惠金额。未使用优惠券时为 0；使用时由促销服务核算，
     * 结果被限制在 [0, 订单原价] 区间内，防止出现负数或超额优惠。
     */
    private BigDecimal calculateDiscount(OrderFormDTO dto, Long tenantId, Long userId, BigDecimal totalAmount) {
        if (dto.getUserCouponId() == null) {
            return BigDecimal.ZERO;
        }
        CouponApplyDTO applyDTO = new CouponApplyDTO();
        applyDTO.setTenantId(tenantId);
        applyDTO.setUserId(userId);
        applyDTO.setUserCouponId(dto.getUserCouponId());
        applyDTO.setOrderAmount(totalAmount);
        CouponApplyResultDTO applyResult = requiredData(promotionClient.apply(applyDTO), "优惠券不可用");

        BigDecimal discount = applyResult.getDiscountAmount();
        if (discount == null) {
            discount = BigDecimal.ZERO;
        }
        if (discount.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO;
        }
        if (discount.compareTo(totalAmount) > 0) {
            return totalAmount;
        }
        return discount;
    }

    /**
     * 计算订单原价：按月数折算套餐单价。
     * 购买月数等于套餐月数时直接取套餐价；否则按 月数/套餐月数 比例折算，保留两位小数（四舍五入）。
     */
    private BigDecimal calculateAmount(PlanDTO plan, int months) {
        BigDecimal price = plan.getPrice() == null ? BigDecimal.ZERO : plan.getPrice();
        int planMonths = plan.getMonths() == null || plan.getMonths() < 1 ? DEFAULT_PLAN_MONTHS : plan.getMonths();
        if (months == planMonths) {
            return price.setScale(2, RoundingMode.HALF_UP);
        }
        return price.multiply(BigDecimal.valueOf(months))
                .divide(BigDecimal.valueOf(planMonths), 2, RoundingMode.HALF_UP);
    }

    // ==================== 支付 ====================

    @Override
    public OrderPayInfoDTO payInfo(Long orderId) {
        Order order = requireOrderIgnoreTenant(orderId);
        OrderPayInfoDTO dto = new OrderPayInfoDTO();
        dto.setOrderId(order.getId());
        dto.setTenantId(order.getTenantId());
        dto.setAmount(order.getRealAmount());
        dto.setStatus(order.getStatus());
        return dto;
    }

    /**
     * 支付成功回调。
     * <ul>
     *   <li>幂等：已支付或已完成直接返回 true；</li>
     *   <li>回调金额必须与订单实付金额精确相等，否则拒绝；</li>
     *   <li>激活订阅并生成账单，任一步失败整个事务回滚，订单保持待支付。</li>
     * </ul>
     */
    @Override
    @Transactional
    public boolean payCallback(Long orderId, PaymentCallbackDTO dto) {
        Order order = requireOrderIgnoreTenant(orderId);
        if (Objects.equals(order.getStatus(), STATUS_PAID) || Objects.equals(order.getStatus(), STATUS_COMPLETED)) {
            return true;
        }
        if (!Objects.equals(order.getStatus(), STATUS_PENDING)) {
            throw new BizException("订单当前状态不可支付");
        }
        if (dto.getAmount() != null && dto.getAmount().compareTo(order.getRealAmount()) != 0) {
            throw new BizException("支付金额与订单金额不一致");
        }

        runInOrderTenant(order.getTenantId(), () -> {
            ActivateAndBillDTO activateDTO = new ActivateAndBillDTO();
            activateDTO.setTenantId(order.getTenantId());
            activateDTO.setPlanId(order.getPlanId());
            activateDTO.setSeats(order.getSeats());
            activateDTO.setMonths(order.getMonths());
            activateDTO.setOrderId(order.getId());
            activateDTO.setTotalAmount(order.getTotalAmount());
            activateDTO.setDiscountAmount(order.getDiscountAmount());
            activateDTO.setRealAmount(order.getRealAmount());
            activateDTO.setPayTime(LocalDateTime.now());
            activateDTO.setChangeType(order.getChangeType());
            activateDTO.setSubscriptionId(order.getSubscriptionId());
            activateDTO.setPreviousSeats(order.getPreviousSeats());
            requiredData(subscriptionClient.activateAndBill(activateDTO), "订阅激活或账单生成失败");

            order.setStatus(STATUS_COMPLETED).setPayTime(activateDTO.getPayTime());
            updateById(order);
        });
        return true;
    }

    /**
     * 退款回调。
     * <ul>
     *   <li>幂等：已退款直接返回 true；</li>
     *   <li>只有已完成或已支付的订单可以退款；</li>
     *   <li>退款时释放优惠券、退账单、取消当前订阅。</li>
     * </ul>
     */
    @Override
    @Transactional
    public boolean refundCallback(Long orderId, RefundCallbackDTO dto) {
        Order order = requireOrderIgnoreTenant(orderId);
        if (Objects.equals(order.getStatus(), STATUS_REFUNDED)) {
            return true;
        }
        if (!Objects.equals(order.getStatus(), STATUS_COMPLETED) && !Objects.equals(order.getStatus(), STATUS_PAID)) {
            throw new BizException("订单当前状态不可退款");
        }

        runInOrderTenant(order.getTenantId(), () -> {
            releaseCoupon(order);
            order.setStatus(STATUS_REFUNDED);
            updateById(order);

            RefundBillDTO refundBillDTO = new RefundBillDTO();
            refundBillDTO.setTenantId(order.getTenantId());
            refundBillDTO.setOrderId(order.getId());
            refundBillDTO.setChangeType(order.getChangeType());
            refundBillDTO.setSubscriptionId(order.getSubscriptionId());
            refundBillDTO.setPreviousSeats(order.getPreviousSeats());
            refundBillDTO.setTargetSeats(order.getSeats());
            requiredData(subscriptionClient.refundBill(refundBillDTO), "账单退款状态更新失败");
            if (!Objects.equals(order.getChangeType(), CHANGE_TYPE_SEAT_UPGRADE)) {
                subscriptionClient.cancelCurrent(order.getTenantId());
            }
        });
        return true;
    }

    // ==================== 查询与取消 ====================

    @Override
    public OrderVO detail(Long orderId) {
        Order order = getById(orderId);
        if (order == null) {
            throw new BizException("订单不存在");
        }
        return toVO(order, true);
    }

    @Override
    public PageDTO<OrderVO> pageOrders(PageQuery query) {
        PageQuery condition = query == null ? new PageQuery() : query;
        Page<Order> page = lambdaQuery()
                .orderByDesc(Order::getCreateTime)
                .page(new Page<>(condition.getPageNo(), condition.getPageSize()));

        List<OrderVO> list = new ArrayList<>();
        for (Order order : page.getRecords()) {
            list.add(toVO(order, false));
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    /** 只能取消待支付订单；取消时释放优惠券。 */
    @Override
    @Transactional
    public boolean cancel(Long orderId) {
        Order order = getById(orderId);
        if (order == null) {
            throw new BizException("订单不存在");
        }
        if (!Objects.equals(order.getStatus(), STATUS_PENDING)) {
            throw new BizException("只有待支付订单可以取消");
        }
        releaseCoupon(order);
        order.setStatus(STATUS_CANCELED);
        return updateById(order);
    }

    // ==================== 工具方法 ====================

    /** 按订单 ID 查询订单，忽略租户条件（支付与退款回调来自第三方，没有租户上下文）。 */
    private Order requireOrderIgnoreTenant(Long orderId) {
        Order order = baseMapper.selectByIdIgnoreTenant(orderId);
        if (order == null) {
            throw new BizException("订单不存在");
        }
        return order;
    }

    /**
     * 在订单所属企业的租户上下文中执行任务，结束后还原调用方原来的租户。
     * 调用方原本没有租户时，执行结束后清空租户上下文。
     */
    private void runInOrderTenant(Long orderTenantId, Runnable task) {
        Long previousTenant = TenantContext.getTenant();
        boolean switched = !Objects.equals(previousTenant, orderTenantId);
        if (switched) {
            TenantContext.setTenant(orderTenantId);
        }
        try {
            task.run();
        } finally {
            if (switched) {
                restoreTenant(previousTenant);
            }
        }
    }

    private void restoreTenant(Long previousTenant) {
        if (previousTenant == null) {
            TenantContext.removeTenant();
        } else {
            TenantContext.setTenant(previousTenant);
        }
    }

    private OrderVO toVO(Order order, boolean withDetails) {
        OrderVO vo = new OrderVO();
        BeanUtils.copyProperties(order, vo);
        if (withDetails) {
            List<OrderDetail> details = detailMapper.selectList(new LambdaQueryWrapper<OrderDetail>()
                    .eq(OrderDetail::getTenantId, order.getTenantId())
                    .eq(OrderDetail::getOrderId, order.getId()));
            List<OrderDetailVO> detailVOs = new ArrayList<>();
            for (OrderDetail detail : details) {
                OrderDetailVO item = new OrderDetailVO();
                BeanUtils.copyProperties(detail, item);
                detailVOs.add(item);
            }
            vo.setDetails(detailVOs);
        }
        return vo;
    }

    /** 释放订单使用的优惠券；订单未使用优惠券时不做任何操作。 */
    private void releaseCoupon(Order order) {
        if (order.getUserCouponId() == null) {
            return;
        }
        CouponReleaseDTO dto = new CouponReleaseDTO();
        dto.setTenantId(order.getTenantId());
        dto.setUserId(order.getUserId());
        dto.setUserCouponId(order.getUserCouponId());
        requiredData(promotionClient.release(dto), "优惠券释放失败");
    }

    /** 从远程响应中取数据；响应失败时使用远程返回的错误信息，无响应时使用默认信息。 */
    private <T> T requiredData(R<T> result, String message) {
        if (result == null || result.getCode() != 200 || result.getData() == null) {
            throw new BizException(result == null ? message : result.getMsg());
        }
        return result.getData();
    }

    /** 当前企业可能尚无订阅；只有通信失败才视为查询错误。 */
    private SubscriptionDTO optionalCurrentSubscription(Long tenantId) {
        R<SubscriptionDTO> result = subscriptionClient.current(tenantId);
        if (result == null || result.getCode() != 200) {
            throw new BizException(result == null ? "无法读取当前订阅" : result.getMsg());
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

    private Long requireUser() {
        Long userId = UserContext.getUser();
        if (userId == null) {
            throw new BizException(401, "请先登录");
        }
        return userId;
    }
}
