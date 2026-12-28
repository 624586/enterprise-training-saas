import { request } from './http'
import type { CompletionReport, EmployeeProgress, ExamStatistics, PageDTO, PageQuery, TenantDashboard } from './types'

// 数据看板域：企业学习看板

/** 企业学习看板数据，recentDays 为活跃度统计的天数范围。 */
export function getTenantDashboard(recentDays = 7) {
  return request<TenantDashboard>({
    url: '/ds/dashboard/tenant',
    method: 'get',
    params: { recentDays },
  })
}

/** 完课、课程和部门统计。 */
export function getCompletionReport(recentDays = 30) {
  return request<CompletionReport>({ url: '/ds/reports/completion', method: 'get', params: { recentDays } })
}

/** 企业考试统计；未指定考试时汇总当前企业。 */
export function getExamReport(examId?: string) {
  return request<ExamStatistics>({ url: '/ds/reports/exam', method: 'get', params: examId ? { examId } : undefined })
}

/** 员工学习进度分页，可按部门筛选。 */
export function getEmployeeProgress(params: PageQuery & { departmentId?: string }) {
  return request<PageDTO<EmployeeProgress>>({ url: '/ds/reports/employees', method: 'get', params })
}
