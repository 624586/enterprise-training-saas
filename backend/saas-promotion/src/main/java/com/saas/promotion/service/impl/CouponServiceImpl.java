package com.saas.promotion.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.saas.api.client.PointsClient;
import com.saas.api.dto.promotion.CouponApplyDTO;
import com.saas.api.dto.promotion.CouponApplyResultDTO;
import com.saas.api.dto.promotion.CouponReleaseDTO;
import com.saas.api.dto.promotion.PointsRewardIssueDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.common.utils.UserContext;
import com.saas.promotion.domain.dto.CouponFormDTO;
import com.saas.promotion.domain.dto.IssueCouponDTO;
import com.saas.promotion.domain.po.Coupon;
import com.saas.promotion.domain.po.UserCoupon;
import com.saas.promotion.domain.vo.CouponVO;
import com.saas.promotion.domain.vo.UserCouponVO;
import com.saas.promotion.mapper.CouponMapper;
import com.saas.promotion.mapper.PointsCouponRewardMapper;
import com.saas.promotion.mapper.UserCouponMapper;
import com.saas.promotion.service.ICouponService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 优惠券业务实现：创建优惠券、发放给用户、下单核销、订单取消时释放。
 * <p>优惠券类型：1满减（达到门槛后减去固定金额）、2折扣（按比例打折）。</p>
 * <p>用户领取记录状态：0未使用 1已使用 2已失效。</p>
 */
@Service
@RequiredArgsConstructor
public class CouponServiceImpl extends ServiceImpl<CouponMapper, Coupon> implements ICouponService {

    private static final Logger log = LoggerFactory.getLogger(CouponServiceImpl.class);

    /** 优惠券类型 */
    private static final int TYPE_FULL_REDUCTION = 1;
    private static final int TYPE_DISCOUNT = 2;

    /** 优惠券状态：1启用 */
    private static final int COUPON_STATUS_ENABLED = 1;

    /** 用户领取记录状态 */
    private static final int USER_COUPON_UNUSED = 0;
    private static final int USER_COUPON_USED = 1;
    private static final int USER_COUPON_INVALID = 2;

    /** 默认每人限领 1 张 */
    private static final int DEFAULT_PER_LIMIT = 1;

    /** 折扣率的折数表示：输入 1 到 10 之间的数字时视为折数，例如 8 表示八折 */
    private static final BigDecimal TEN = BigDecimal.TEN;

    private final UserCouponMapper userCouponMapper;
    private final PointsCouponRewardMapper pointsCouponRewardMapper;
    private final PointsClient pointsClient;

    // ==================== 创建与查询 ====================

    @Override
    @Transactional
    public Long createCoupon(CouponFormDTO dto) {
        Long tenantId = requireTenant();
        validateType(dto.getType(), dto.getDiscount());
        if (dto.getBeginTime() != null && dto.getEndTime() != null
                && dto.getBeginTime().isAfter(dto.getEndTime())) {
            throw new BizException("开始时间不能晚于结束时间");
        }

        Coupon coupon = new Coupon()
                .setTenantId(tenantId)
                .setName(dto.getName().trim())
                .setType(dto.getType())
                .setDiscount(dto.getDiscount())
                .setThreshold(dto.getThreshold())
                .setTotalNum(dto.getTotalNum())
                .setIssuedNum(0)
                .setPerLimit(perLimitOrDefault(dto.getPerLimit()))
                .setBeginTime(dto.getBeginTime())
                .setEndTime(dto.getEndTime())
                .setStatus(COUPON_STATUS_ENABLED);
        save(coupon);
        return coupon.getId();
    }

    @Override
    public PageDTO<CouponVO> pageCoupons(PageQuery query) {
        PageQuery condition = query == null ? new PageQuery() : query;
        Page<Coupon> page = lambdaQuery()
                .orderByDesc(Coupon::getCreateTime)
                .page(new Page<>(condition.getPageNo(), condition.getPageSize()));

        List<CouponVO> list = new ArrayList<>();
        for (Coupon coupon : page.getRecords()) {
            list.add(toCouponVO(coupon));
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    @Override
    public List<UserCouponVO> myCoupons() {
        Long tenantId = requireTenant();
        Long userId = requireUser();
        List<UserCoupon> userCoupons = userCouponMapper.selectList(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getTenantId, tenantId)
                .eq(UserCoupon::getUserId, userId)
                .orderByDesc(UserCoupon::getCreateTime));
        if (CollectionUtils.isEmpty(userCoupons)) {
            return new ArrayList<>();
        }

        Map<Long, Coupon> couponById = loadCouponsById(userCoupons);
        List<UserCouponVO> result = new ArrayList<>();
        for (UserCoupon userCoupon : userCoupons) {
            Coupon coupon = couponById.get(userCoupon.getCouponId());
            if (coupon != null) {
                result.add(toUserCouponVO(userCoupon, coupon));
            }
        }
        return result;
    }

    /** 查询当前企业尚未使用的共享订阅券。 */
    @Override
    public List<UserCouponVO> tenantCoupons() {
        Long tenantId = requireTenant();
        List<UserCoupon> userCoupons = userCouponMapper.selectList(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getTenantId, tenantId)
                .isNull(UserCoupon::getUserId)
                .eq(UserCoupon::getStatus, USER_COUPON_UNUSED)
                .orderByAsc(UserCoupon::getCreateTime));
        if (CollectionUtils.isEmpty(userCoupons)) {
            return new ArrayList<>();
        }

        Map<Long, Coupon> couponById = loadCouponsById(userCoupons);
        List<UserCouponVO> result = new ArrayList<>();
        for (UserCoupon userCoupon : userCoupons) {
            Coupon coupon = couponById.get(userCoupon.getCouponId());
            if (coupon != null && isCouponUsableNow(coupon, LocalDateTime.now())) {
                result.add(toUserCouponVO(userCoupon, coupon));
            }
        }
        return result;
    }

    /** 企业管理员查看订阅券时再核对一次积分档位，补偿上次服务调用失败的发券。 */
    @Override
    @Transactional
    public void syncPointsRewardForCurrentTenant() {
        Long tenantId = requireTenant();
        com.saas.common.domain.R<Long> points;
        try {
            points = pointsClient.tenantTotal(tenantId);
        } catch (Exception ex) {
            log.warn("企业订阅券积分档位补偿检查失败，tenantId={}, message={}", tenantId, ex.getMessage());
            return;
        }
        if (points == null || points.getCode() != 200 || points.getData() == null) {
            return;
        }
        PointsRewardIssueDTO dto = new PointsRewardIssueDTO();
        dto.setTenantId(tenantId);
        dto.setTotalPoints(points.getData());
        issuePointsRewards(dto);
    }

    /**
     * 按企业累计积分发放订阅券。奖励记录先以唯一键抢占档位，
     * 再在同一事务内创建券模板和企业共享券，重复调用不会重复发放。
     */
    @Override
    @Transactional
    public int issuePointsRewards(PointsRewardIssueDTO dto) {
        if (dto == null || dto.getTenantId() == null || dto.getTenantId() <= 0
                || dto.getTotalPoints() == null || dto.getTotalPoints() < 0) {
            throw new BizException("积分奖励参数不完整");
        }
        Long previousTenant = TenantContext.getTenant();
        boolean switched = !Objects.equals(previousTenant, dto.getTenantId());
        if (switched) {
            TenantContext.setTenant(dto.getTenantId());
        }
        try {
            int issued = 0;
            int[] thresholds = {100, 500, 1000};
            BigDecimal[] amounts = {
                    new BigDecimal("50.00"),
                    new BigDecimal("300.00"),
                    new BigDecimal("700.00")
            };
            for (int i = 0; i < thresholds.length; i++) {
                int threshold = thresholds[i];
                if (dto.getTotalPoints() < threshold) {
                    continue;
                }

                Long couponId = IdWorker.getId();
                Long userCouponId = IdWorker.getId();
                int claimed = pointsCouponRewardMapper.insertIfAbsent(
                        IdWorker.getId(), dto.getTenantId(), threshold, couponId, userCouponId);
                if (claimed == 0) {
                    continue;
                }

                LocalDateTime now = LocalDateTime.now();
                Coupon coupon = new Coupon()
                        .setId(couponId)
                        .setTenantId(dto.getTenantId())
                        .setName("企业学习积分订阅券（" + threshold + "积分档）")
                        .setType(TYPE_FULL_REDUCTION)
                        .setDiscount(amounts[i])
                        .setThreshold(BigDecimal.ZERO)
                        .setTotalNum(1)
                        .setIssuedNum(1)
                        .setPerLimit(1)
                        .setBeginTime(now)
                        .setStatus(COUPON_STATUS_ENABLED);
                baseMapper.insert(coupon);

                userCouponMapper.insert(new UserCoupon()
                        .setId(userCouponId)
                        .setTenantId(dto.getTenantId())
                        .setUserId(null)
                        .setCouponId(couponId)
                        .setStatus(USER_COUPON_UNUSED));
                issued++;
            }
            return issued;
        } finally {
            restoreTenant(switched, previousTenant);
        }
    }

    /** 批量查询用户领取记录对应的优惠券模板，返回以优惠券 ID 为 key 的 Map。 */
    private Map<Long, Coupon> loadCouponsById(List<UserCoupon> userCoupons) {
        List<Long> couponIds = new ArrayList<>();
        for (UserCoupon userCoupon : userCoupons) {
            if (!couponIds.contains(userCoupon.getCouponId())) {
                couponIds.add(userCoupon.getCouponId());
            }
        }
        Map<Long, Coupon> couponById = new HashMap<>();
        for (Coupon coupon : listByIds(couponIds)) {
            couponById.putIfAbsent(coupon.getId(), coupon);
        }
        return couponById;
    }

    // ==================== 发放 ====================

    /**
     * 向用户发放优惠券。
     * <ul>
     *   <li>受优惠券剩余库存约束，发完即止；</li>
     *   <li>每人最多领取 perLimit 张，已达上限的用户跳过；</li>
     *   <li>至少成功发放一张，否则抛出异常。</li>
     * </ul>
     */
    @Override
    @Transactional
    public int issue(Long couponId, IssueCouponDTO dto) {
        Long tenantId = requireTenant();
        Coupon coupon = getById(couponId);
        if (coupon == null || !Objects.equals(coupon.getStatus(), COUPON_STATUS_ENABLED)) {
            throw new BizException("优惠券不存在或已停用");
        }

        int remaining = coupon.getTotalNum() - issuedCountOf(coupon);
        if (remaining <= 0) {
            throw new BizException("优惠券已发完");
        }

        // 去重后按顺序发放，同一用户只处理一次
        List<Long> userIds = new ArrayList<>(new LinkedHashSet<>(dto.getUserIds()));
        int issued = 0;
        for (Long userId : userIds) {
            if (userId == null || issued >= remaining) {
                continue;
            }
            if (hasReachedLimit(tenantId, userId, couponId, coupon.getPerLimit())) {
                continue;
            }
            userCouponMapper.insert(new UserCoupon()
                    .setTenantId(tenantId)
                    .setUserId(userId)
                    .setCouponId(couponId)
                    .setStatus(USER_COUPON_UNUSED));
            issued++;
        }

        if (issued == 0) {
            throw new BizException("没有可发放的用户或均已达领取上限");
        }
        coupon.setIssuedNum(issuedCountOf(coupon) + issued);
        updateById(coupon);
        return issued;
    }

    private int issuedCountOf(Coupon coupon) {
        return coupon.getIssuedNum() == null ? 0 : coupon.getIssuedNum();
    }

    private boolean hasReachedLimit(Long tenantId, Long userId, Long couponId, Integer perLimit) {
        long owned = userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getTenantId, tenantId)
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getCouponId, couponId));
        return owned >= perLimit;
    }

    // ==================== 核销与释放 ====================

    /**
     * 下单时核销优惠券，返回优惠金额。
     * <ul>
     *   <li>领取记录必须属于该用户且未使用；</li>
     *   <li>优惠券模板必须启用且在有效期内，否则把领取记录置为失效后抛异常；</li>
     *   <li>满减要求订单金额不低于门槛；折扣按比例计算。</li>
     * </ul>
     */
    @Override
    @Transactional
    public CouponApplyResultDTO apply(CouponApplyDTO dto) {
        requireApplyParams(dto.getTenantId(), dto.getUserId(), dto.getUserCouponId());

        Long previousTenant = TenantContext.getTenant();
        boolean switched = !Objects.equals(previousTenant, dto.getTenantId());
        if (switched) {
            TenantContext.setTenant(dto.getTenantId());
        }
        try {
            return doApply(dto);
        } finally {
            restoreTenant(switched, previousTenant);
        }
    }

    private CouponApplyResultDTO doApply(CouponApplyDTO dto) {
        UserCoupon userCoupon = findUserCoupon(dto.getTenantId(), dto.getUserId(), dto.getUserCouponId());
        if (userCoupon == null || !Objects.equals(userCoupon.getStatus(), USER_COUPON_UNUSED)) {
            throw new BizException("优惠券不可用");
        }

        Coupon coupon = getById(userCoupon.getCouponId());
        LocalDateTime now = LocalDateTime.now();
        if (!isCouponUsableNow(coupon, now)) {
            // 注意：这里先把领取记录置为失效再抛异常，但异常会回滚本事务，
            // 因此失效状态实际不会保存。这是现有行为，保持不变。
            userCoupon.setStatus(USER_COUPON_INVALID);
            userCouponMapper.updateById(userCoupon);
            throw new BizException("优惠券已过期或不可用");
        }

        BigDecimal orderAmount = dto.getOrderAmount() == null ? BigDecimal.ZERO : dto.getOrderAmount();
        BigDecimal discountAmount;
        String description;
        if (Objects.equals(coupon.getType(), TYPE_FULL_REDUCTION)) {
            discountAmount = fullReductionAmount(coupon, orderAmount);
            description = "满减优惠";
        } else {
            BigDecimal rate = normalizeRate(coupon.getDiscount());
            discountAmount = discountAmount(orderAmount, rate);
            description = rate.multiply(TEN).stripTrailingZeros().toPlainString() + "折优惠";
        }

        userCoupon.setStatus(USER_COUPON_USED).setUsedTime(now);
        userCouponMapper.updateById(userCoupon);

        CouponApplyResultDTO result = new CouponApplyResultDTO();
        result.setUserCouponId(userCoupon.getId());
        result.setDiscountAmount(discountAmount);
        result.setDescription(description);
        return result;
    }

    /** 满减金额：订单金额需达到门槛，优惠额不超过订单金额，保留两位小数。 */
    private BigDecimal fullReductionAmount(Coupon coupon, BigDecimal orderAmount) {
        if (orderAmount.compareTo(coupon.getThreshold()) < 0) {
            throw new BizException("订单金额未达到优惠券门槛");
        }
        return coupon.getDiscount().min(orderAmount).setScale(2, RoundingMode.HALF_UP);
    }

    /** 折扣金额 = 订单金额 × (1 − 折扣率)，保留两位小数。 */
    private BigDecimal discountAmount(BigDecimal orderAmount, BigDecimal rate) {
        return orderAmount.multiply(BigDecimal.ONE.subtract(rate)).setScale(2, RoundingMode.HALF_UP);
    }

    /** 优惠券模板可用：已启用、未到开始时间、未过结束时间。 */
    private boolean isCouponUsableNow(Coupon coupon, LocalDateTime now) {
        if (coupon == null || !Objects.equals(coupon.getStatus(), COUPON_STATUS_ENABLED)) {
            return false;
        }
        if (coupon.getBeginTime() != null && now.isBefore(coupon.getBeginTime())) {
            return false;
        }
        return coupon.getEndTime() == null || !now.isAfter(coupon.getEndTime());
    }

    /**
     * 订单取消时释放优惠券：未过期的回到未使用，已过期的标记为失效。
     * 领取记录不存在或未处于已使用状态时视为已释放，直接返回成功。
     */
    @Override
    @Transactional
    public boolean release(CouponReleaseDTO dto) {
        requireApplyParams(dto.getTenantId(), dto.getUserId(), dto.getUserCouponId());

        Long previousTenant = TenantContext.getTenant();
        boolean switched = !Objects.equals(previousTenant, dto.getTenantId());
        if (switched) {
            TenantContext.setTenant(dto.getTenantId());
        }
        try {
            return doRelease(dto);
        } finally {
            restoreTenant(switched, previousTenant);
        }
    }

    private boolean doRelease(CouponReleaseDTO dto) {
        UserCoupon userCoupon = findUserCoupon(dto.getTenantId(), dto.getUserId(), dto.getUserCouponId());
        if (userCoupon == null || !Objects.equals(userCoupon.getStatus(), USER_COUPON_USED)) {
            return true;
        }

        Coupon coupon = getById(userCoupon.getCouponId());
        boolean expired = coupon != null && coupon.getEndTime() != null
                && coupon.getEndTime().isBefore(LocalDateTime.now());
        if (expired) {
            userCoupon.setStatus(USER_COUPON_INVALID);
        } else {
            userCoupon.setStatus(USER_COUPON_UNUSED).setUsedTime(null);
        }
        return userCouponMapper.updateById(userCoupon) > 0;
    }

    // ==================== 工具方法 ====================

    /** 查询属于指定用户的领取记录，同时限定企业，防止跨企业操作。 */
    private UserCoupon findUserCoupon(Long tenantId, Long userId, Long userCouponId) {
        return userCouponMapper.selectOne(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getId, userCouponId)
                .eq(UserCoupon::getTenantId, tenantId)
                .and(wrapper -> wrapper.eq(UserCoupon::getUserId, userId).or().isNull(UserCoupon::getUserId))
                .last("limit 1"));
    }

    private void requireApplyParams(Long tenantId, Long userId, Long userCouponId) {
        if (tenantId == null || userId == null || userCouponId == null) {
            throw new BizException("优惠券参数不完整");
        }
    }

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

    /**
     * 校验优惠券类型与折扣值。
     * 满减类型不检查折扣；折扣类型需要通过 normalizeRate 校验取值范围。
     */
    private void validateType(Integer type, BigDecimal discount) {
        if (!Objects.equals(type, TYPE_FULL_REDUCTION) && !Objects.equals(type, TYPE_DISCOUNT)) {
            throw new BizException("优惠券类型仅支持 1满减、2折扣");
        }
        if (Objects.equals(type, TYPE_DISCOUNT)) {
            normalizeRate(discount);
        }
    }

    /**
     * 把折扣值统一为折扣率（0 到 1 之间，不含边界）。
     * 输入 0 到 1 视为小数折扣率（如 0.8 表示八折）；输入 1 到 10 视为折数（如 8 表示八折，即 0.8）。
     * 边界说明：输入恰好为 1 时按小数处理，即折扣率 1（不打折），而折扣率 1 属于非法值，会被拒绝。
     */
    private BigDecimal normalizeRate(BigDecimal discount) {
        if (discount == null) {
            throw new BizException("折扣值不能为空");
        }
        // 不大于 1 视为小数折扣率；大于 1 视为折数，需要除以 10 换算
        BigDecimal rate = discount;
        if (discount.compareTo(BigDecimal.ONE) > 0) {
            rate = discount.divide(TEN, 4, RoundingMode.HALF_UP);
        }
        if (rate.compareTo(BigDecimal.ZERO) <= 0 || rate.compareTo(BigDecimal.ONE) >= 0) {
            throw new BizException("折扣值应在0到1之间，或使用1到10表示折数");
        }
        return rate;
    }

    private int perLimitOrDefault(Integer perLimit) {
        return perLimit == null || perLimit < 1 ? DEFAULT_PER_LIMIT : perLimit;
    }

    private CouponVO toCouponVO(Coupon coupon) {
        CouponVO vo = new CouponVO();
        BeanUtils.copyProperties(coupon, vo);
        return vo;
    }

    private UserCouponVO toUserCouponVO(UserCoupon userCoupon, Coupon coupon) {
        UserCouponVO vo = new UserCouponVO();
        vo.setId(userCoupon.getId());
        vo.setCouponId(coupon.getId());
        vo.setName(coupon.getName());
        vo.setType(coupon.getType());
        vo.setDiscount(coupon.getDiscount());
        vo.setThreshold(coupon.getThreshold());
        vo.setStatus(userCoupon.getStatus());
        vo.setBeginTime(coupon.getBeginTime());
        vo.setEndTime(coupon.getEndTime());
        vo.setUsedTime(userCoupon.getUsedTime());
        return vo;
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
