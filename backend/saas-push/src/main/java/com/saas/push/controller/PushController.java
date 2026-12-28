package com.saas.push.controller;

import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.push.domain.dto.PushFormDTO;
import com.saas.push.domain.vo.PushProgressVO;
import com.saas.push.domain.vo.PushTaskVO;
import com.saas.push.service.IPushTaskService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 推送中心接口：创建推送、查看进度、暂停/恢复/撤回、失败重推。
 */
@Api(tags = "推送中心")
@RestController
@RequestMapping("/tasks")
@RequiredArgsConstructor
public class PushController {

    private final IPushTaskService pushTaskService;

    @ApiOperation("创建推送任务")
    @PostMapping
    public R<Long> createTask(@Valid @RequestBody PushFormDTO dto) {
        return R.ok(pushTaskService.createTask(dto));
    }

    @ApiOperation("查询推送进度")
    @GetMapping("/{id}/progress")
    public R<PushProgressVO> progress(@PathVariable("id") Long id) {
        return R.ok(pushTaskService.progress(id));
    }

    @ApiOperation("分页查询推送任务")
    @GetMapping("/page")
    public R<PageDTO<PushTaskVO>> pageTasks(PageQuery query) {
        return R.ok(pushTaskService.pageTasks(query));
    }

    @ApiOperation("暂停推送任务")
    @PutMapping("/{id}/pause")
    public R<Void> pause(@PathVariable("id") Long id) {
        pushTaskService.pause(id);
        return R.ok();
    }

    @ApiOperation("恢复推送任务")
    @PutMapping("/{id}/resume")
    public R<Void> resume(@PathVariable("id") Long id) {
        pushTaskService.resume(id);
        return R.ok();
    }

    @ApiOperation("撤回推送任务")
    @PutMapping("/{id}/withdraw")
    public R<Void> withdraw(@PathVariable("id") Long id) {
        pushTaskService.withdraw(id);
        return R.ok();
    }

    @ApiOperation("重推失败和待处理明细")
    @PostMapping("/{id}/retry")
    public R<Integer> retry(@PathVariable("id") Long id) {
        return R.ok(pushTaskService.retry(id));
    }
}
