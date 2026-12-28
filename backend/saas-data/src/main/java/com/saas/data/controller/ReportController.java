package com.saas.data.controller;

import com.saas.api.dto.stat.ExamStatDTO;
import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.data.domain.vo.CompletionReportVO;
import com.saas.data.domain.vo.EmployeeProgressVO;
import com.saas.data.service.IDataStatService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 企业数据报表接口。
 */
@Api(tags = "企业数据报表")
@RestController
@RequestMapping("/reports")
@RequiredArgsConstructor
public class ReportController {

    private final IDataStatService dataStatService;

    @ApiOperation("完课率与活跃度报表")
    @GetMapping("/completion")
    public R<CompletionReportVO> completion(
            @RequestParam(value = "recentDays", required = false) Integer recentDays) {
        return R.ok(dataStatService.completionReport(recentDays));
    }

    @ApiOperation("考试成绩分析")
    @GetMapping("/exam")
    public R<ExamStatDTO> exam(@RequestParam(value = "examId", required = false) Long examId) {
        return R.ok(dataStatService.examReport(examId));
    }

    @ApiOperation("员工学习进度")
    @GetMapping("/employees")
    public R<PageDTO<EmployeeProgressVO>> employees(
            @RequestParam(value = "departmentId", required = false) Long departmentId,
            PageQuery query) {
        return R.ok(dataStatService.employeeProgress(departmentId, query.getPageNo(), query.getPageSize()));
    }
}