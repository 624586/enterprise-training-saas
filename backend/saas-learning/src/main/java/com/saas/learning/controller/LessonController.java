package com.saas.learning.controller;

import com.saas.common.domain.R;
import com.saas.learning.domain.dto.AssignLessonDTO;
import com.saas.learning.domain.vo.LessonVO;
import com.saas.learning.service.ILessonService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 课表接口（我的课表 = 员工被指派或推送的学习任务）。
 */
@Api(tags = "我的课表")
@RestController
@RequestMapping("/lessons")
@RequiredArgsConstructor
public class LessonController {

    private final ILessonService lessonService;

    /** 指派学习：推送服务调用，也可用于直接测试。 */
    @ApiOperation("指派学习")
    @PostMapping("/assign")
    public R<Long> assign(@RequestBody AssignLessonDTO dto) {
        return R.ok(lessonService.assign(dto));
    }

    /** 当前登录员工的课表列表。 */
    @ApiOperation("我的课表")
    @GetMapping("/my")
    public R<List<LessonVO>> myLessons() {
        return R.ok(lessonService.myLessons());
    }

    /** 单条课表详情。 */
    @ApiOperation("课表详情")
    @GetMapping("/{id}")
    public R<LessonVO> getLesson(@PathVariable("id") Long id) {
        return R.ok(lessonService.getLessonVO(id));
    }
}
