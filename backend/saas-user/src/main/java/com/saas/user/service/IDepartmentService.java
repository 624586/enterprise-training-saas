package com.saas.user.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.user.domain.dto.DepartmentFormDTO;
import com.saas.user.domain.po.Department;
import com.saas.user.domain.vo.DepartmentVO;

import java.util.List;

/**
 * 部门业务接口。
 */
public interface IDepartmentService extends IService<Department> {

    Long createDepartment(DepartmentFormDTO dto);

    boolean updateDepartment(Long id, DepartmentFormDTO dto);

    boolean deleteDepartment(Long id);

    List<DepartmentVO> tree();
}