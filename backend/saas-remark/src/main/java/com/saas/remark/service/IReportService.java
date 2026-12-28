package com.saas.remark.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.saas.common.domain.dto.PageDTO;
import com.saas.common.domain.query.PageQuery;
import com.saas.remark.domain.dto.ReportAuditDTO;
import com.saas.remark.domain.dto.ReportFormDTO;
import com.saas.remark.domain.po.Report;
import com.saas.remark.domain.vo.ReportVO;

/**
 * 举报业务接口。
 */
public interface IReportService extends IService<Report> {

    Long submit(ReportFormDTO dto);

    PageDTO<ReportVO> pageReports(Integer status, PageQuery query);

    boolean audit(Long id, ReportAuditDTO dto);
}