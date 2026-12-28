package com.saas.remark.controller;

import com.saas.common.domain.R;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.remark.domain.dto.ReportAuditDTO;
import com.saas.remark.domain.dto.ReportFormDTO;
import com.saas.remark.domain.vo.ReportVO;
import com.saas.remark.service.IReportService;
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

/**
 * 举报接口：员工提交举报，管理员分页查看并审核。
 */
@Api(tags = "举报审核")
@RestController
@RequestMapping("/reports")
@RequiredArgsConstructor
public class ReportController {

    private final IReportService reportService;

    @ApiOperation("提交举报")
    @PostMapping
    public R<Long> submit(@Valid @RequestBody ReportFormDTO dto) {
        return R.ok(reportService.submit(dto));
    }

    @ApiOperation("分页查询举报")
    @GetMapping("/page")
    public R<PageDTO<ReportVO>> page(@RequestParam(value = "status", required = false) Integer status,
                                     PageQuery query) {
        return R.ok(reportService.pageReports(status, query));
    }

    /** 审核结果：1 已处理，2 驳回。 */
    @ApiOperation("审核举报")
    @PutMapping("/{id}/audit")
    public R<Boolean> audit(@PathVariable("id") Long id, @Valid @RequestBody ReportAuditDTO dto) {
        return R.ok(reportService.audit(id, dto));
    }
}
