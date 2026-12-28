package com.saas.tenant.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.client.MemberClient;
import com.saas.api.dto.plan.ActivateAndBillDTO;
import com.saas.api.dto.plan.ActivateSubscriptionDTO;
import com.saas.api.dto.plan.RefundBillDTO;
import com.saas.api.dto.plan.PlanDTO;
import com.saas.api.dto.stat.MemberStatDTO;
import com.saas.api.dto.plan.SeatPricingDTO;
import com.saas.api.dto.plan.SeatUsageDTO;
import com.saas.api.dto.plan.SubscriptionDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.tenant.domain.po.Bill;
import com.saas.tenant.domain.po.Subscription;
import com.saas.tenant.domain.po.Tenant;
import com.saas.tenant.mapper.BillMapper;
import com.saas.tenant.mapper.SubscriptionMapper;
import com.saas.tenant.mapper.TenantMapper;
import com.saas.tenant.service.IPlanService;
import com.saas.tenant.service.ISubscriptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 企业订阅业务实现。
 * <p>订阅状态（见 Subscription 实体）：0待生效 1生效 2到期 3取消。
 * 同一企业同一时间只允许一条生效订阅；切换套餐时旧订阅置为 3，新建一条订阅。</p>
 */
@Service
@RequiredArgsConstructor
public class SubscriptionServiceImpl extends ServiceImpl<SubscriptionMapper, Subscription>
        implements ISubscriptionService {

    /** 订阅状态：1生效 2到期 3取消 */
    private static final int STATUS_ACTIVE = 1;
    private static final int STATUS_EXPIRED = 2;
    private static final int STATUS_CANCELLED = 3;

    /** 套餐状态：1启用 */
    private static final int PLAN_STATUS_ENABLED = 1;

    /** 企业状态：0试用 1正常 2欠费 3停用 */
    private static final int TENANT_STATUS_NORMAL = 1;
    private static final int TENANT_STATUS_OVERDUE = 2;
    private static final int TENANT_STATUS_DISABLED = 3;

    /** 到期宽限天数：宽限期内保留数据并只读，宽限期结束后停用企业 */
    private static final int GRACE_DAYS = 7;

    /** 账单状态：1已支付 2已退款 */
    private static final int BILL_STATUS_PAID = 1;
    private static final int BILL_STATUS_REFUNDED = 2;

    private final IPlanService planService;
    private final TenantMapper tenantMapper;
    private final BillMapper billMapper;
    private final MemberClient memberClient;

    /** 每人每年单价，按席位计价时使用 */
    @Value("${saas.subscription.seat-price:100.00}")
    private BigDecimal seatPricePerYear;
    /** 允许购买的最小席位数 */
    @Value("${saas.subscription.min-seats:1}")
    private int minSeats;
    /** 允许购买的最大席位数 */
    @Value("${saas.subscription.max-seats:10000}")
    private int maxSeats;

    // ==================== 激活与续费 ====================

    @Override
    @Transactional
    public SubscriptionDTO activate(ActivateSubscriptionDTO dto) {
        if (dto.getTenantId() == null || dto.getTenantId() == 0) {
            throw new BizException("缺少企业上下文");
        }
        if (dto.getPlanId() == null) {
            throw new BizException("套餐不能为空");
        }

        // 写入订阅与企业表依赖租户上下文，这里切换到目标企业，结束后还原
        Long previousTenant = TenantContext.getTenant();
        boolean switched = !Objects.equals(previousTenant, dto.getTenantId());
        if (switched) {
            TenantContext.setTenant(dto.getTenantId());
        }
        try {
            return doActivate(dto);
        } finally {
            restoreTenant(switched, previousTenant);
        }
    }

    /** 激活逻辑：校验套餐与席位 -> 按当前订阅决定续费、替换或新建 -> 同步企业到期时间。 */
    private SubscriptionDTO doActivate(ActivateSubscriptionDTO dto) {
        PlanDTO plan = planService.getPlan(dto.getPlanId());
        int seats = dto.getSeats() == null ? plan.getMinSeats() : dto.getSeats();
        if (!Objects.equals(plan.getStatus(), PLAN_STATUS_ENABLED)) {
            throw new BizException("套餐已停用");
        }
        SeatPricingDTO pricing = seatPricing();
        if (seats < pricing.getMinSeats() || seats > pricing.getMaxSeats()) {
            throw new BizException("席位数需要在 " + pricing.getMinSeats() + "-" + pricing.getMaxSeats() + " 之间");
        }
        int months = dto.getMonths() == null || dto.getMonths() < 1 ? plan.getMonths() : dto.getMonths();
        LocalDateTime now = LocalDateTime.now();

        Subscription current = findActiveSubscription(dto.getTenantId());
        Subscription target;
        if (current == null) {
            // 首次订阅：直接新建
            target = createSubscription(dto.getTenantId(), plan.getId(), seats, now, months);
        } else if (Objects.equals(current.getPlanId(), plan.getId())) {
            // 同一套餐续费：在未过期的结束时间基础上顺延
            target = renewSubscription(current, seats, now, months);
        } else {
            // 更换套餐：旧订阅置为取消，新建一条订阅
            current.setStatus(STATUS_CANCELLED);
            updateById(current);
            target = createSubscription(dto.getTenantId(), plan.getId(), seats, now, months);
        }

        Tenant tenant = tenantMapper.selectById(dto.getTenantId());
        if (tenant != null) {
            tenant.setExpireTime(target.getEndTime()).setStatus(TENANT_STATUS_NORMAL);
            tenantMapper.updateById(tenant);
        }
        return toDTO(target);
    }

    /** 新建一条生效订阅。 */
    private Subscription createSubscription(Long tenantId, Long planId, int seats, LocalDateTime now, int months) {
        Subscription subscription = new Subscription()
                .setTenantId(tenantId)
                .setPlanId(planId)
                .setSeats(seats)
                .setStartTime(now)
                .setEndTime(now.plusMonths(months))
                .setStatus(STATUS_ACTIVE);
        save(subscription);
        return subscription;
    }

    /**
     * 同套餐续费。若原订阅仍未过期，从原结束时间顺延；已过期则从当前时间起算。
     */
    private Subscription renewSubscription(Subscription current, int seats, LocalDateTime now, int months) {
        LocalDateTime base = now;
        if (current.getEndTime() != null && current.getEndTime().isAfter(now)) {
            base = current.getEndTime();
        }
        current.setSeats(seats)
                .setEndTime(base.plusMonths(months))
                .setPendingSeats(null)
                .setPendingSeatsEffectiveAt(null)
                .setStatus(STATUS_ACTIVE);
        updateById(current);
        return current;
    }

    @Override
    @Transactional
    public SubscriptionDTO activateAndBill(ActivateAndBillDTO dto) {
        SubscriptionDTO subscription;
        if (Objects.equals(dto.getChangeType(), 1)) {
            subscription = applySeatUpgrade(dto);
        } else {
            ActivateSubscriptionDTO activateDTO = new ActivateSubscriptionDTO();
            activateDTO.setTenantId(dto.getTenantId());
            activateDTO.setPlanId(dto.getPlanId());
            activateDTO.setSeats(dto.getSeats());
            activateDTO.setMonths(dto.getMonths());
            subscription = activate(activateDTO);
        }

        // 激活成功后写入完整账单金额；当前流程尚未启用积分抵扣。
        LocalDateTime payTime = dto.getPayTime() == null ? LocalDateTime.now() : dto.getPayTime();
        billMapper.insert(new Bill()
                .setTenantId(dto.getTenantId())
                .setOrderId(dto.getOrderId())
                .setSubscriptionId(subscription.getId())
                .setAmount(dto.getTotalAmount())
                .setDiscountAmount(dto.getDiscountAmount() == null ? BigDecimal.ZERO : dto.getDiscountAmount())
                .setPointsDeduction(BigDecimal.ZERO)
                .setPayAmount(dto.getRealAmount())
                .setStatus(BILL_STATUS_PAID)
                .setPayTime(payTime));
        return subscription;
    }

    @Override
    public SeatPricingDTO seatPricing() {
        SeatPricingDTO pricing = new SeatPricingDTO();
        pricing.setUnitPricePerYear(seatPricePerYear);
        pricing.setMinSeats(minSeats);
        pricing.setMaxSeats(maxSeats);
        return pricing;
    }

    @Override
    public SeatUsageDTO seatUsage(Long tenantId) {
        SeatUsageDTO usage = new SeatUsageDTO();
        SubscriptionDTO subscription = current(tenantId);
        if (subscription == null || subscription.getSeats() == null || subscription.getSeats() <= 0) {
            usage.setSeats(0);
            usage.setUsedSeats(0L);
            usage.setRemainingSeats(0L);
            return usage;
        }
        long usedSeats = 0L;
        R<MemberStatDTO> statResult = memberClient.stats(tenantId);
        if (statResult != null && statResult.getCode() == 200 && statResult.getData() != null
                && statResult.getData().getTotalMembers() != null) {
            usedSeats = statResult.getData().getTotalMembers();
        }
        int seatLimit = subscription.getPendingSeats() == null
                ? subscription.getSeats() : Math.min(subscription.getSeats(), subscription.getPendingSeats());
        usage.setSeats(seatLimit);
        usage.setUsedSeats(usedSeats);
        usage.setRemainingSeats(Math.max(0L, seatLimit - usedSeats));
        usage.setStatus(subscription.getStatus());
        return usage;
    }

    // ==================== 查询 ====================

    @Override
    public SubscriptionDTO current(Long tenantId) {
        requireTenantId(tenantId);

        Long previousTenant = TenantContext.getTenant();
        boolean switched = !Objects.equals(previousTenant, tenantId);
        if (switched) {
            TenantContext.setTenant(tenantId);
        }
        try {
            Subscription current = findActiveSubscription(tenantId);
            if (current == null) {
                return null;
            }
            // 到期处理：宽限期内保留数据但限制新增，宽限期结束后停用企业（数据保留）
            LocalDateTime now = LocalDateTime.now();
            boolean changed = false;
            if (current.getPendingSeats() != null && current.getPendingSeatsEffectiveAt() != null
                    && !current.getPendingSeatsEffectiveAt().isAfter(now)) {
                current.setSeats(current.getPendingSeats())
                        .setPendingSeats(null)
                        .setPendingSeatsEffectiveAt(null);
                changed = true;
            }
            if (current.getEndTime() != null && current.getEndTime().isBefore(now)) {
                boolean inGracePeriod = !now.isAfter(current.getEndTime().plusDays(GRACE_DAYS));
                current.setStatus(STATUS_EXPIRED);
                changed = true;

                Tenant tenant = tenantMapper.selectById(tenantId);
                if (tenant != null) {
                    tenant.setStatus(inGracePeriod ? TENANT_STATUS_OVERDUE : TENANT_STATUS_DISABLED);
                    tenantMapper.updateById(tenant);
                }
            }
            if (changed) {
                updateById(current);
            }
            return toDTO(current);
        } finally {
            restoreTenant(switched, previousTenant);
        }
    }

    @Override
    public PageDTO<Bill> pageBills(Long tenantId, PageQuery query) {
        requireTenantId(tenantId);

        Long previousTenant = TenantContext.getTenant();
        boolean switched = !Objects.equals(previousTenant, tenantId);
        if (switched) {
            TenantContext.setTenant(tenantId);
        }
        try {
            Page<Bill> page = new Page<>(query.getPageNo(), query.getPageSize());
            LambdaQueryWrapper<Bill> wrapper = new LambdaQueryWrapper<Bill>()
                    .eq(Bill::getTenantId, tenantId)
                    .orderByDesc(Bill::getCreateTime);
            billMapper.selectPage(page, wrapper);
            return new PageDTO<>(page.getTotal(), page.getPages(), page.getRecords());
        } finally {
            restoreTenant(switched, previousTenant);
        }
    }

    /**
     * 安排到期時減少席位。新席位不得低於當前員工數；傳入當前席位數可撤銷已安排的降席。
     */
    @Override
    @Transactional
    public SubscriptionDTO scheduleSeatReduction(Integer seats) {
        Long tenantId = TenantContext.getTenant();
        requireTenantId(tenantId);
        if (seats == null) {
            throw new BizException("請指定到期後席位數");
        }

        Subscription current = findActiveSubscriptionForUpdate(tenantId);
        LocalDateTime now = LocalDateTime.now();
        if (current == null || current.getEndTime() == null || !current.getEndTime().isAfter(now)) {
            throw new BizException("当前没有有效订阅，无法安排减少席位");
        }

        if (Objects.equals(seats, current.getSeats())) {
            if (current.getPendingSeats() == null) {
                return toDTO(current);
            }
            current.setPendingSeats(null).setPendingSeatsEffectiveAt(null);
            updateById(current);
            return toDTO(current);
        }
        if (seats < minSeats || seats >= current.getSeats()) {
            throw new BizException("到期后席位数必须小于当前席位数，且不少于 " + minSeats);
        }

        R<MemberStatDTO> statResult = memberClient.stats(tenantId);
        if (statResult == null || statResult.getCode() != 200 || statResult.getData() == null
                || statResult.getData().getTotalMembers() == null) {
            throw new BizException("无法读取当前员工人数，请稍后重试");
        }
        long usedSeats = statResult.getData().getTotalMembers();
        if (seats < usedSeats) {
            throw new BizException("到期后席位数不能少于当前员工人数 " + usedSeats);
        }

        current.setPendingSeats(seats).setPendingSeatsEffectiveAt(current.getEndTime());
        updateById(current);
        return toDTO(current);
    }

    // ==================== 取消与退款 ====================

    @Override
    @Transactional
    public boolean cancelCurrent(Long tenantId) {
        requireTenantId(tenantId);

        Long previousTenant = TenantContext.getTenant();
        boolean switched = !Objects.equals(previousTenant, tenantId);
        if (switched) {
            TenantContext.setTenant(tenantId);
        }
        try {
            Subscription current = findActiveSubscription(tenantId);
            if (current != null) {
                current.setStatus(STATUS_CANCELLED);
                updateById(current);
            }

            // 企业同时置为停用，到期时间设为当前时间
            Tenant tenant = tenantMapper.selectById(tenantId);
            if (tenant != null) {
                tenant.setStatus(TENANT_STATUS_DISABLED).setExpireTime(LocalDateTime.now());
                tenantMapper.updateById(tenant);
            }
            return true;
        } finally {
            restoreTenant(switched, previousTenant);
        }
    }

    @Override
    @Transactional
    public boolean refundBill(RefundBillDTO dto) {
        Long tenantId = dto == null ? null : dto.getTenantId();
        Long orderId = dto == null ? null : dto.getOrderId();
        if (tenantId == null || tenantId == 0 || orderId == null) {
            throw new BizException("账单退款参数不完整");
        }

        Long previousTenant = TenantContext.getTenant();
        boolean switched = !Objects.equals(previousTenant, tenantId);
        if (switched) {
            TenantContext.setTenant(tenantId);
        }
        try {
            Bill bill = billMapper.selectOne(new LambdaQueryWrapper<Bill>()
                    .eq(Bill::getTenantId, tenantId)
                    .eq(Bill::getOrderId, orderId));
            if (bill == null) {
                throw new BizException("订单账单不存在");
            }
            if (Objects.equals(bill.getStatus(), BILL_STATUS_REFUNDED)) {
                return true;
            }
            if (!Objects.equals(bill.getStatus(), BILL_STATUS_PAID)) {
                throw new BizException("只有已支付账单可以退款");
            }

            Subscription subscriptionToRestore = null;
            if (Objects.equals(dto.getChangeType(), 1)) {
                if (dto.getSubscriptionId() == null || dto.getPreviousSeats() == null || dto.getTargetSeats() == null) {
                    throw new BizException("席位升级退款参数不完整");
                }
                subscriptionToRestore = getById(dto.getSubscriptionId());
                if (subscriptionToRestore == null
                        || !Objects.equals(subscriptionToRestore.getTenantId(), tenantId)
                        || !Objects.equals(subscriptionToRestore.getSeats(), dto.getTargetSeats())) {
                    throw new BizException("订阅已有后续席位变更，暂不能自动回滚本次升级");
                }
            }

            int affectedRows = billMapper.update(null, new LambdaUpdateWrapper<Bill>()
                    .eq(Bill::getTenantId, tenantId)
                    .eq(Bill::getOrderId, orderId)
                    .eq(Bill::getStatus, BILL_STATUS_PAID)
                    .set(Bill::getStatus, BILL_STATUS_REFUNDED));
            if (affectedRows == 1) {
                if (subscriptionToRestore != null) {
                    subscriptionToRestore.setSeats(dto.getPreviousSeats());
                    updateById(subscriptionToRestore);
                }
                return true;
            }

            // 并发重复回调时，另一请求可能已先完成退款；此时仍按幂等成功处理。
            Bill latest = billMapper.selectOne(new LambdaQueryWrapper<Bill>()
                    .eq(Bill::getTenantId, tenantId)
                    .eq(Bill::getOrderId, orderId));
            if (latest != null && Objects.equals(latest.getStatus(), BILL_STATUS_REFUNDED)) {
                return true;
            }
            throw new BizException("账单退款状态更新失败");
        } finally {
            restoreTenant(switched, previousTenant);
        }
    }

    // ==================== 工具方法 ====================

    /** 查询企业当前生效的订阅（状态为生效中，结束时间最晚的一条）。 */
    private Subscription findActiveSubscription(Long tenantId) {
        return lambdaQuery()
                .eq(Subscription::getTenantId, tenantId)
                .eq(Subscription::getStatus, STATUS_ACTIVE)
                .orderByDesc(Subscription::getEndTime)
                .last("limit 1")
                .one();
    }

    /** 带行锁读取当前订阅，避免同时安排两次席位变更。 */
    private Subscription findActiveSubscriptionForUpdate(Long tenantId) {
        return lambdaQuery()
                .eq(Subscription::getTenantId, tenantId)
                .eq(Subscription::getStatus, STATUS_ACTIVE)
                .orderByDesc(Subscription::getEndTime)
                .last("limit 1 for update")
                .one();
    }

    /** 校验升级订单仍对应原订阅与席位数，并立即增加席位，不延长订阅时间。 */
    private SubscriptionDTO applySeatUpgrade(ActivateAndBillDTO dto) {
        requireTenantId(dto.getTenantId());
        if (dto.getSubscriptionId() == null || dto.getPreviousSeats() == null || dto.getSeats() == null) {
            throw new BizException("席位升级参数不完整");
        }

        Long previousTenant = TenantContext.getTenant();
        boolean switched = !Objects.equals(previousTenant, dto.getTenantId());
        if (switched) {
            TenantContext.setTenant(dto.getTenantId());
        }
        try {
            Subscription current = lambdaQuery()
                    .eq(Subscription::getId, dto.getSubscriptionId())
                    .eq(Subscription::getTenantId, dto.getTenantId())
                    .last("limit 1 for update")
                    .one();
            LocalDateTime now = LocalDateTime.now();
            if (current == null || !Objects.equals(current.getTenantId(), dto.getTenantId())
                    || !Objects.equals(current.getStatus(), STATUS_ACTIVE)
                    || !Objects.equals(current.getSeats(), dto.getPreviousSeats())
                    || current.getEndTime() == null || !current.getEndTime().isAfter(now)) {
                throw new BizException("当前订阅已发生变化或到期，请刷新后重新下单");
            }
            SeatPricingDTO pricing = seatPricing();
            if (dto.getSeats() <= dto.getPreviousSeats()
                    || dto.getSeats() < pricing.getMinSeats() || dto.getSeats() > pricing.getMaxSeats()) {
                throw new BizException("升级后的席位数无效");
            }
            current.setSeats(dto.getSeats());
            updateById(current);
            return toDTO(current);
        } finally {
            restoreTenant(switched, previousTenant);
        }
    }

    private void requireTenantId(Long tenantId) {
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
    }

    /** 还原切换前的租户上下文：切换前无租户则清空，否则恢复原值。 */
    private void restoreTenant(boolean switched, Long previousTenant) {
        if (!switched) {
            return;
        }
        if (previousTenant == null) {
            TenantContext.removeTenant();
        } else {
            TenantContext.setTenant(previousTenant);
        }
    }

    private SubscriptionDTO toDTO(Subscription subscription) {
        SubscriptionDTO dto = new SubscriptionDTO();
        BeanUtils.copyProperties(subscription, dto);
        return dto;
    }
}
