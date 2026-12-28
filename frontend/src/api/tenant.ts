import { request } from './http'
import type { InviteCode, PageDTO, PageQuery, Tenant, TenantForm } from './types'

// 企业域：企业管理与邀请码

/** 分页检索企业，支持关键字与状态筛选。 */
export function getTenantPage(params: PageQuery & { keyword?: string; status?: number }) {
  return request<PageDTO<Tenant>>({ url: '/ts/tenants/page', method: 'get', params })
}

/** 创建企业。 */
export function createTenant(data: TenantForm) {
  return request<string>({ url: '/ts/tenants', method: 'post', data })
}

/** 企业详情。 */
export function getTenant(id: string) {
  return request<Tenant>({ url: `/ts/tenants/${id}`, method: 'get' })
}

/** 编辑企业信息。 */
export function updateTenant(id: string, data: TenantForm) {
  return request<boolean>({ url: `/ts/tenants/${id}`, method: 'put', data })
}

/** 修改企业状态。 */
export function updateTenantStatus(id: string, status: number) {
  return request<boolean>({ url: `/ts/tenants/${id}/status`, method: 'put', params: { status } })
}

/** 生成邀请码。 */
export function createInviteCode(data: { departmentId?: string; roleId?: string; maxTimes?: number; expireTime?: string }) {
  return request<InviteCode>({ url: '/ts/invite-codes', method: 'post', data })
}

/** 分页查询邀请码。 */
export function getInviteCodePage(params: PageQuery) {
  return request<PageDTO<InviteCode>>({ url: '/ts/invite-codes/page', method: 'get', params })
}
