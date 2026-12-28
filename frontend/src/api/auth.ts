import { request } from './http'
import type { AccessContext, EmployeeRegisterForm, EnterpriseApplication, EnterpriseApplyForm, EnterpriseCompanyForm, LoginResult, Member, PageDTO, PageQuery, Role, TenantAccess } from './types'

// 认证与身份域：登录、退出、注册、角色查询，以及身份上下文与企业列表

/** 登录，返回令牌与身份信息。 */
export function login(data: { phone: string; password: string }) {
  return request<LoginResult>({ url: '/as/auth/login', method: 'post', data })
}

/** 退出登录，服务端吊销当前令牌。 */
export function logout() {
  return request<void>({ url: '/as/auth/logout', method: 'post' })
}

/** 自助注册用户（仅保留兼容，前端注册入口已拆分为企业管理员与员工两条）。 */
export function register(data: { phone: string; password: string; name?: string }) {
  return request<string>({ url: '/us/users/register', method: 'post', data })
}

/** 企业管理员注册并提交入驻申请，返回申请 ID，审核通过前不会创建企业。 */
export function registerEnterpriseAdmin(data: EnterpriseApplyForm) {
  return request<string>({ url: '/us/users/register-admin', method: 'post', data })
}

/** 员工注册：创建账号并凭邀请码加入企业。 */
export function registerEmployee(data: EmployeeRegisterForm) {
  return request<Member>({ url: '/us/users/register-employee', method: 'post', data })
}

/** 已登录用户提交入驻申请，驳回后可再次提交。 */
export function submitEnterpriseApplication(data: EnterpriseCompanyForm) {
  return request<string>({ url: '/us/users/enterprise-application', method: 'post', data })
}

/** 当前用户最近一次企业入驻申请，用于展示审核状态。 */
export function getMyEnterpriseApplication() {
  return request<EnterpriseApplication | null>({ url: '/us/users/enterprise-application/my', method: 'get' })
}

/** 分页查询角色。 */
export function getRolePage(params: PageQuery) {
  return request<PageDTO<Role>>({ url: '/as/roles/page', method: 'get', params })
}

/** 当前登录用户的身份上下文：角色、默认企业、平台角色等。 */
export function getAccessContext() {
  return request<AccessContext>({ url: '/as/auth/context', method: 'get' })
}

/** 当前用户实际加入的企业列表。 */
export function getMyTenants() {
  return request<TenantAccess[]>({ url: '/as/auth/tenants', method: 'get' })
}
