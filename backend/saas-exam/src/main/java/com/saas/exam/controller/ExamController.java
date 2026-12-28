package com.saas.exam.controller;

import com.saas.api.dto.stat.ExamStatDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.exam.domain.dto.ExamFormDTO;
import com.saas.exam.domain.dto.SubmitExamDTO;
import com.saas.exam.domain.vo.ExamRecordVO;
import com.saas.exam.domain.vo.ExamResultVO;
import com.saas.exam.domain.vo.ExamTakeVO;
import com.saas.exam.service.IExamService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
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
 * 考试接口：组卷、答题、提交批阅、成绩统计与答卷详情。
 */
@Api(tags = "考试")
@RestController
@RequestMapping("/exams")
@RequiredArgsConstructor
public class ExamController {

    private final IExamService examService;

    @ApiOperation("创建考试")
    @PostMapping
    public R<Long> createExam(@Valid @RequestBody ExamFormDTO dto) {
        return R.ok(examService.createExam(dto));
    }

    @ApiOperation("更新考试题目和时长")
    @PutMapping("/{examId}")
    public R<Boolean> updateExam(@PathVariable("examId") Long examId,
                                 @Valid @RequestBody ExamFormDTO dto) {
        return R.ok(examService.updateExam(examId, dto));
    }

    /** 学员答题前获取试卷（不含答案）。 */
    @ApiOperation("按小节获取考试（答题用）")
    @GetMapping("/section/{sectionId}")
    public R<ExamTakeVO> getExamBySection(@PathVariable("sectionId") Long sectionId) {
        return R.ok(examService.getExamBySection(sectionId));
    }

    /** 组卷页读取已有试卷；小节尚未创建试卷时返回空。 */
    @ApiOperation("组卷页按小节读取考试配置")
    @GetMapping("/section/{sectionId}/authoring")
    public R<ExamTakeVO> getExamForAuthoring(@PathVariable("sectionId") Long sectionId) {
        return R.ok(examService.getExamForAuthoring(sectionId));
    }

    /** 提交答卷后立即自动批阅，返回每题的判定结果。 */
    @ApiOperation("提交考试并自动批阅")
    @PostMapping("/{examId}/submit")
    public R<List<ExamResultVO>> submit(@PathVariable("examId") Long examId,
                                        @RequestBody SubmitExamDTO dto) {
        return R.ok(examService.submit(examId, dto));
    }

    @ApiOperation("我的考试记录")
    @GetMapping("/records/my")
    public R<PageDTO<ExamRecordVO>> myRecords(PageQuery query) {
        return R.ok(examService.myRecords(query));
    }

    @ApiOperation("企业考试统计")
    @GetMapping("/stats")
    public R<ExamStatDTO> stats(@RequestParam("tenantId") Long tenantId,
                                @RequestParam(value = "examId", required = false) Long examId) {
        return R.ok(examService.stats(tenantId, examId));
    }

    @ApiOperation("考试记录详情")
    @GetMapping("/records/{id}")
    public R<List<ExamResultVO>> recordDetail(@PathVariable("id") Long id) {
        return R.ok(examService.recordDetail(id));
    }
}
