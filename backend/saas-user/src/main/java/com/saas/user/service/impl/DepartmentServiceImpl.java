package com.saas.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.saas.common.exception.BizException;
import com.saas.common.utils.TenantContext;
import com.saas.user.domain.dto.DepartmentFormDTO;
import com.saas.user.domain.po.Department;
import com.saas.user.domain.po.Member;
import com.saas.user.domain.vo.DepartmentVO;
import com.saas.user.mapper.DepartmentMapper;
import com.saas.user.mapper.MemberMapper;
import com.saas.user.service.IDepartmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 部门业务实现。
 * <p>部门为树形结构，parentId 为 0 或空表示顶层部门。删除前必须没有下级部门且没有成员。</p>
 */
@Service
@RequiredArgsConstructor
public class DepartmentServiceImpl extends ServiceImpl<DepartmentMapper, Department> implements IDepartmentService {

    /** 顶层部门的父 ID */
    private static final long ROOT_PARENT_ID = 0L;

    private final MemberMapper memberMapper;

    @Override
    @Transactional
    public Long createDepartment(DepartmentFormDTO dto) {
        Long tenantId = requireTenant();
        Long parentId = normalizeParentId(dto.getParentId());
        validateParent(parentId);

        Department department = new Department()
                .setTenantId(tenantId)
                .setParentId(parentId)
                .setName(dto.getName().trim())
                .setSort(dto.getSort() == null ? nextSort(tenantId, parentId) : dto.getSort());
        save(department);
        return department.getId();
    }

    @Override
    @Transactional
    public boolean updateDepartment(Long id, DepartmentFormDTO dto) {
        Department department = getById(id);
        if (department == null) {
            throw new BizException("部门不存在");
        }
        Long parentId = normalizeParentId(dto.getParentId());
        if (Objects.equals(id, parentId)) {
            throw new BizException("上级部门不能是自己");
        }
        validateParent(parentId);

        department.setParentId(parentId)
                .setName(dto.getName().trim());
        // 未传排序时保留原有顺序，新增部门由后端自动生成
        if (dto.getSort() != null) {
            department.setSort(dto.getSort());
        }
        return updateById(department);
    }

    @Override
    @Transactional
    public boolean deleteDepartment(Long id) {
        Department department = getById(id);
        if (department == null) {
            throw new BizException("部门不存在");
        }
        long childCount = lambdaQuery().eq(Department::getParentId, id).count();
        if (childCount > 0) {
            throw new BizException("存在下级部门，不能删除");
        }
        long memberCount = memberMapper.selectCount(new LambdaQueryWrapper<Member>()
                .eq(Member::getDepartmentId, id));
        if (memberCount > 0) {
            throw new BizException("部门下存在成员，不能删除");
        }
        return removeById(id);
    }

    /**
     * 查询当前企业的部门树。
     * <p>先把所有部门按排序字段平铺加载，再通过 parentId 把子部门挂到父部门下。
     * 父部门不存在（例如被删除的脏数据）时，子部门提升为顶层，避免丢失。</p>
     */
    @Override
    public List<DepartmentVO> tree() {
        List<Department> departments = lambdaQuery()
                .orderByAsc(Department::getSort)
                .orderByAsc(Department::getCreateTime)
                .list();

        Map<Long, DepartmentVO> nodeById = new LinkedHashMap<>();
        for (Department department : departments) {
            DepartmentVO vo = new DepartmentVO();
            BeanUtils.copyProperties(department, vo);
            nodeById.put(department.getId(), vo);
        }

        List<DepartmentVO> roots = new ArrayList<>();
        for (DepartmentVO node : nodeById.values()) {
            boolean isRoot = node.getParentId() == null
                    || node.getParentId() == ROOT_PARENT_ID
                    || !nodeById.containsKey(node.getParentId());
            if (isRoot) {
                roots.add(node);
            } else {
                nodeById.get(node.getParentId()).getChildren().add(node);
            }
        }
        return roots;
    }

    /** 父部门 ID 为空时视为顶层部门。 */
    private Long normalizeParentId(Long parentId) {
        return parentId == null ? ROOT_PARENT_ID : parentId;
    }

    /** 计算同级部门的下一个排序值：取同级最大排序 + 1。 */
    private Integer nextSort(Long tenantId, Long parentId) {
        Department last = lambdaQuery()
                .eq(Department::getTenantId, tenantId)
                .eq(Department::getParentId, parentId)
                .orderByDesc(Department::getSort)
                .last("limit 1")
                .one();
        if (last == null || last.getSort() == null) {
            return 1;
        }
        return last.getSort() + 1;
    }

    /** 校验父部门存在；顶层部门无需校验。 */
    private void validateParent(Long parentId) {
        if (parentId == null || parentId == ROOT_PARENT_ID) {
            return;
        }
        if (getById(parentId) == null) {
            throw new BizException("上级部门不存在");
        }
    }

    private Long requireTenant() {
        Long tenantId = TenantContext.getTenant();
        if (tenantId == null || tenantId == 0) {
            throw new BizException("缺少企业上下文");
        }
        return tenantId;
    }
}
