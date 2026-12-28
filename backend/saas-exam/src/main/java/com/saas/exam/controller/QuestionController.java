package com.saas.exam.controller;

import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.exam.domain.dto.QuestionFormDTO;
import com.saas.exam.domain.vo.QuestionTakeVO;
import com.saas.exam.service.IQuestionService;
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
 * 题库接口：题目的创建、管理端编辑与分页查询。
 */
@Api(tags = "题库")
@RestController
@RequestMapping("/questions")
@RequiredArgsConstructor
public class QuestionController {

    private final IQuestionService questionService;

    @ApiOperation("创建题目")
    @PostMapping
    public R<Long> createQuestion(@Valid @RequestBody QuestionFormDTO dto) {
        return R.ok(questionService.createQuestion(dto));
    }

    @ApiOperation("获取题目编辑内容")
    @GetMapping("/{questionId}/authoring")
    public R<QuestionFormDTO> getQuestionForEditing(@PathVariable Long questionId) {
        return R.ok(questionService.getQuestionForEditing(questionId));
    }

    @ApiOperation("修改题目")
    @PutMapping("/{questionId}")
    public R<Boolean> updateQuestion(@PathVariable Long questionId,
                                     @Valid @RequestBody QuestionFormDTO dto) {
        return R.ok(questionService.updateQuestion(questionId, dto));
    }

    @ApiOperation("分页查询题目")
    @GetMapping("/page")
    public R<PageDTO<QuestionTakeVO>> pageQuestions(PageQuery query) {
        return R.ok(questionService.pageQuestions(query));
    }
}
