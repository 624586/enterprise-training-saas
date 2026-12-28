package com.saas.tenant.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.api.dto.plan.PlanDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.common.exception.BizException;
import com.saas.tenant.domain.dto.PlanFormDTO;
import com.saas.tenant.domain.po.Plan;
import com.saas.tenant.mapper.PlanMapper;
import com.saas.tenant.service.IPlanService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 套餐业务实现。
 * <p>套餐按可服务的席位区间（minSeats~maxSeats）定价，状态：0停用 1启用。</p>
 */
@Service
@RequiredArgsConstructor
public class PlanServiceImpl extends ServiceImpl<PlanMapper, Plan> implements IPlanService {

    /** 套餐状态 */
    private static final int STATUS_DISABLED = 0;
    private static final int STATUS_ENABLED = 1;

    @Override
    @Transactional
    public Long createPlan(PlanFormDTO dto) {
        validateForm(dto);
        Plan plan = new Plan()
                .setName(dto.getName().trim())
                .setMinSeats(dto.getMinSeats())
                .setMaxSeats(dto.getMaxSeats())
                .setPrice(dto.getPrice())
                .setMonths(dto.getMonths())
                .setFeatures(dto.getFeatures())
                .setStatus(STATUS_ENABLED);
        save(plan);
        return plan.getId();
    }

    @Override
    public PageDTO<PlanDTO> pagePlans(PageQuery query, Integer status) {
        // 查询参数为空时使用默认分页
        PageQuery condition = query == null ? new PageQuery() : query;
        Page<Plan> page = lambdaQuery()
                .eq(status != null, Plan::getStatus, status)
                .orderByAsc(Plan::getMinSeats)
                .page(new Page<>(condition.getPageNo(), condition.getPageSize()));

        List<PlanDTO> list = new ArrayList<>();
        for (Plan plan : page.getRecords()) {
            list.add(toDTO(plan));
        }
        return new PageDTO<>(page.getTotal(), page.getPages(), list);
    }

    @Override
    public Long defaultPlanId() {
        Plan plan = lambdaQuery()
                .eq(Plan::getStatus, 1)
                .orderByAsc(Plan::getMinSeats)
                .last("limit 1")
                .one();
        if (plan == null) {
            throw new BizException("平台尚未配置可用套餐");
        }
        return plan.getId();
    }

    @Override
    public PlanDTO getPlan(Long id) {
        return toDTO(requirePlan(id));
    }

    @Override
    @Transactional
    public boolean updatePlan(Long id, PlanFormDTO dto) {
        validateForm(dto);
        Plan plan = requirePlan(id);
        plan.setName(dto.getName().trim())
                .setMinSeats(dto.getMinSeats())
                .setMaxSeats(dto.getMaxSeats())
                .setPrice(dto.getPrice())
                .setMonths(dto.getMonths())
                .setFeatures(dto.getFeatures());
        return updateById(plan);
    }

    @Override
    @Transactional
    public boolean updateStatus(Long id, Integer status) {
        boolean validStatus = status != null && (status == STATUS_DISABLED || status == STATUS_ENABLED);
        if (!validStatus) {
            throw new BizException("套餐状态仅支持0停用、1启用");
        }
        requirePlan(id);
        return lambdaUpdate().eq(Plan::getId, id).set(Plan::getStatus, status).update();
    }

    private Plan requirePlan(Long id) {
        Plan plan = getById(id);
        if (plan == null) {
            throw new BizException("套餐不存在");
        }
        return plan;
    }

    /** 校验席位区间：最大人数不能小于最小人数，且两者都必须填写。 */
    private void validateForm(PlanFormDTO dto) {
        boolean missing = dto.getMaxSeats() == null || dto.getMinSeats() == null;
        if (missing || dto.getMaxSeats() < dto.getMinSeats()) {
            throw new BizException("最大人数不能小于最小人数");
        }
    }

    private PlanDTO toDTO(Plan plan) {
        PlanDTO dto = new PlanDTO();
        BeanUtils.copyProperties(plan, dto);
        return dto;
    }
}
