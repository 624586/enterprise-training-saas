package com.saas.course.controller;

import com.saas.common.domain.R;
import com.saas.course.domain.dto.SectionFormDTO;
import com.saas.course.domain.vo.SectionVO;
import com.saas.course.service.ISectionService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 小节接口：小节增删改，以及按章节查询小节。
 */
@Api(tags = "课程小节")
@RestController
@RequestMapping("/sections")
@RequiredArgsConstructor
public class SectionController {

    private final ISectionService sectionService;

    @ApiOperation("创建小节")
    @PostMapping
    public R<Long> createSection(@Valid @RequestBody SectionFormDTO dto) {
        return R.ok(sectionService.createSection(dto));
    }

    @ApiOperation("编辑小节")
    @PutMapping("/{id}")
    public R<Boolean> updateSection(@PathVariable("id") Long id, @Valid @RequestBody SectionFormDTO dto) {
        return R.ok(sectionService.updateSection(id, dto));
    }

    @ApiOperation("删除小节")
    @DeleteMapping("/{id}")
    public R<Boolean> deleteSection(@PathVariable("id") Long id) {
        return R.ok(sectionService.deleteSection(id));
    }

    @ApiOperation("查询章节的小节")
    @GetMapping
    public R<List<SectionVO>> listByChapter(@RequestParam("chapterId") Long chapterId) {
        return R.ok(sectionService.listByChapter(chapterId));
    }
}
