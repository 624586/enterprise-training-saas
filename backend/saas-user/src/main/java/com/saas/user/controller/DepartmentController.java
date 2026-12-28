package com.saas.user.controller;

import com.saas.common.domain.R;
import com.saas.user.domain.dto.DepartmentFormDTO;
import com.saas.user.domain.vo.DepartmentVO;
import com.saas.user.service.IDepartmentService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 部门管理接口：部门的增删改与部门树。
 */
@Api(tags = "部门管理")
@RestController
@RequestMapping("/departments")
@RequiredArgsConstructor
public class DepartmentController {

    private final IDepartmentService departmentService;

    @ApiOperation("创建部门")
    @PostMapping
    public R<Long> create(@Valid @RequestBody DepartmentFormDTO dto) {
        return R.ok(departmentService.createDepartment(dto));
    }

    @ApiOperation("修改部门")
    @PutMapping("/{id}")
    public R<Boolean> update(@PathVariable("id") Long id, @Valid @RequestBody DepartmentFormDTO dto) {
        return R.ok(departmentService.updateDepartment(id, dto));
    }

    @ApiOperation("删除部门")
    @DeleteMapping("/{id}")
    public R<Boolean> delete(@PathVariable("id") Long id) {
        return R.ok(departmentService.deleteDepartment(id));
    }

    @ApiOperation("部门树")
    @GetMapping("/tree")
    public R<List<DepartmentVO>> tree() {
        return R.ok(departmentService.tree());
    }
}
