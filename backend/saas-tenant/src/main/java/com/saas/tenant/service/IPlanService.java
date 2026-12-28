package com.saas.tenant.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.api.dto.plan.PlanDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.tenant.domain.dto.PlanFormDTO;
import com.saas.tenant.domain.po.Plan;

/**
 * 套餐业务接口。
 */
public interface IPlanService extends IService<Plan> {

    Long createPlan(PlanFormDTO dto);

    PageDTO<PlanDTO> pagePlans(PageQuery query, Integer status);

    PlanDTO getPlan(Long id);

    /** 默认套餐：按席位计价时内部使用。 */
    Long defaultPlanId();

    boolean updatePlan(Long id, PlanFormDTO dto);

    boolean updateStatus(Long id, Integer status);
}
