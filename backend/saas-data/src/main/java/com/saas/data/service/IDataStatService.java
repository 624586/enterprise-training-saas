package com.saas.data.service;

import com.saas.api.dto.stat.ExamStatDTO;
import com.saas.common.domain.dto.PageDTO;
import com.saas.data.domain.vo.CompletionReportVO;
import com.saas.data.domain.vo.EmployeeProgressVO;
import com.saas.data.domain.vo.TenantDashboardVO;

/**
 * 企业数据统计业务接口。
 */
public interface IDataStatService {

    /** 企业学习看板 */
    TenantDashboardVO dashboard(Integer recentDays);

    /** 完课率与活跃度报表 */
    CompletionReportVO completionReport(Integer recentDays);

    /** 考试成绩分析 */
    ExamStatDTO examReport(Long examId);

    /** 员工学习进度分页 */
    PageDTO<EmployeeProgressVO> employeeProgress(Long departmentId, Integer pageNo, Integer pageSize);
}