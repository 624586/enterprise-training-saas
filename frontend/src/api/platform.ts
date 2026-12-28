import { request } from './http'
import type { EnterpriseApplication, ExchangeCode, InvoiceApplication, PageDTO, PageQuery, PlatformAuditLog, PlatformDashboard, PlatformUser, PlatformRole, Tenant, TenantPointsSummary } from './types'

// 平台运营域（/ops）：经营看板、企业运营、入驻审核、平台账号

/** 平台经营看板。 */
export function getPlatformDashboard() {
  return request<PlatformDashboard>({ url: '/ops/dashboard', method: 'get' })
}

/** 平台端入驻申请分页。 */
export function getEnterpriseApplicationPage(params: PageQuery & { status?: number; keyword?: string }) {
  return request<PageDTO<EnterpriseApplication>>({ url: '/ops/applications/page', method: 'get', params })
}

/** 审核通过，服务端会创建企业并绑定申请人为企业管理员。 */
export function approveEnterpriseApplication(id: string) {
  return request<string>({ url: `/ops/applications/${id}/approve`, method: 'post' })
}

/** 驳回入驻申请，必须给出原因。 */
export function rejectEnterpriseApplication(id: string, reason: string) {
  return request<boolean>({ url: `/ops/applications/${id}/reject`, method: 'post', params: { reason } })
}

/** 平台端分页查询企业。 */
export function getPlatformTenantPage(params: PageQuery & { keyword?: string; status?: number }) {
  return request<PageDTO<Tenant>>({ url: '/ops/tenants/page', method: 'get', params })
}

/** 平台管理员按企业查询学习积分总数。 */
export function getPlatformTenantPoints(tenantIds: string[]) {
  return request<TenantPointsSummary[]>({ url: '/ops/tenants/points', method: 'get', params: { tenantIds: tenantIds.join(',') } })
}

/** 平台端启用或停用企业。 */
export function updatePlatformTenantStatus(id: string, status: number) {
  return request<boolean>({ url: `/ops/tenants/${id}/status`, method: 'put', params: { status } })
}

/** 平台管理员更新企业展示名称与 Logo。 */
export function updatePlatformTenantBranding(id: string, data: { name: string; logo?: string }) {
  return request<boolean>({ url: `/ops/tenants/${id}/branding`, method: 'put', data })
}

/** 平台系统管理员批量生成企业兑换码。 */
export function createPlatformExchangeCodes(data: { count: number; targetId?: string; expireTime?: string }) {
  return request<string[]>({ url: '/ops/exchange-codes/batch', method: 'post', data })
}

/** 平台系统管理员分页查询兑换码及兑换企业。 */
export function getPlatformExchangeCodePage(params: PageQuery & { status?: number }) {
  return request<PageDTO<ExchangeCode>>({ url: '/ops/exchange-codes/page', method: 'get', params })
}

/** 分页查询平台运营账号。 */
export function getPlatformOperatorPage(params: PageQuery & { keyword?: string }) {
  return request<PageDTO<PlatformUser>>({ url: '/ops/operators/page', method: 'get', params })
}

/** 修改平台账号的平台角色。 */
export function updatePlatformRole(userId: string, role: PlatformRole) {
  return request<boolean>({ url: `/ops/operators/${userId}/role`, method: 'put', params: { role } })
}

/** 启用或禁用平台账号。禁用后该账号已有登录立即失效。 */
export function updatePlatformUserStatus(userId: string, status: number) {
  return request<boolean>({ url: `/ops/operators/${userId}/status`, method: 'put', params: { status } })
}

/** 平台超级管理员分页查询企业发票申请。 */
export function getPlatformInvoicePage(params: PageQuery & { tenantId?: string; status?: number }) {
  return request<PageDTO<InvoiceApplication>>({ url: '/ops/invoices/page', method: 'get', params })
}

/** 登记已开具发票的号码和下载链接。 */
export function issuePlatformInvoice(id: string, tenantId: string, data: { invoiceNumber: string; downloadUrl: string }) {
  return request<boolean>({ url: `/ops/invoices/${id}/issue`, method: 'post', params: { tenantId }, data })
}

/** 驳回发票申请并记录原因。 */
export function rejectPlatformInvoice(id: string, tenantId: string, rejectReason: string) {
  return request<boolean>({ url: `/ops/invoices/${id}/reject`, method: 'post', params: { tenantId }, data: { rejectReason } })
}

/** 平台超级管理员查询关键操作审计记录。 */
export function getPlatformAuditLogPage(params: PageQuery & {
  tenantId?: string
  operatorId?: string
  action?: string
  resourceId?: string
}) {
  return request<PageDTO<PlatformAuditLog>>({ url: '/ops/audit-logs/page', method: 'get', params })
}
