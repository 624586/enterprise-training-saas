import { request } from './http'
import type { TenantDashboard } from './types'

// 数据看板域：企业学习看板

/** 企业学习看板数据，recentDays 为活跃度统计的天数范围。 */
export function getTenantDashboard(recentDays = 7) {
  return request<TenantDashboard>({
    url: '/ds/dashboard/tenant',
    method: 'get',
    params: { recentDays },
  })
}
