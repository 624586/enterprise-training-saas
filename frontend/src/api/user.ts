import { request } from './http'
import type {
  Department,
  DepartmentForm,
  Member,
  MemberForm,
  MemberImportItem,
  MemberImportResult,
  MemberOption,
  PageDTO,
  PageQuery,
  TenantForm,
  UserInfo,
} from './types'

// 用户与组织域：加入企业、部门树、成员管理与用户资料

/** 使用邀请码加入企业。 */
export function joinTenant(inviteCode: string) {
  return request<Member>({ url: '/us/members/join', method: 'post', data: { inviteCode } })
}

/** 部门树。 */
export function getDepartmentTree() {
  return request<Department[]>({ url: '/us/departments/tree', method: 'get' })
}

/** 创建部门。 */
export function createDepartment(data: DepartmentForm) {
  return request<string>({ url: '/us/departments', method: 'post', data })
}

/** 编辑部门。 */
export function updateDepartment(id: string, data: DepartmentForm) {
  return request<boolean>({ url: `/us/departments/${id}`, method: 'put', data })
}

/** 删除部门，存在下级部门或成员时不允许删除。 */
export function deleteDepartment(id: string) {
  return request<boolean>({ url: `/us/departments/${id}`, method: 'delete' })
}

/** 分页查询本企业成员。 */
export function getMemberPage(params: PageQuery) {
  return request<PageDTO<Member>>({ url: '/us/members/page', method: 'get', params })
}

/** 修改成员的部门、角色、工号或状态。 */
export function updateMember(id: string, data: MemberForm) {
  return request<boolean>({ url: `/us/members/${id}`, method: 'put', data })
}

/** 移出成员。 */
export function removeMember(id: string) {
  return request<boolean>({ url: `/us/members/${id}`, method: 'delete' })
}

/** 批量导入成员，可统一指定部门与角色。 */
export function importMembers(data: { departmentId?: string; roleId?: string; members: MemberImportItem[] }) {
  return request<MemberImportResult>({ url: '/us/members/import', method: 'post', data })
}

/** 管理员重置成员密码。 */
export function resetMemberPassword(id: string, password: string) {
  return request<boolean>({ url: `/us/members/${id}/reset-password`, method: 'post', data: { password } })
}

/** 推送选人选项：用户名、手机号与部门。 */
export function getMemberOptions(tenantId: string) {
  return request<MemberOption[]>({ url: '/us/members/options', method: 'get', params: { tenantId } })
}

/** 用户基础资料。 */
export function getUser(id: string) {
  return request<UserInfo>({ url: `/us/users/${id}`, method: 'get' })
}

/** 自助创建企业，当前用户成为该企业的管理员。 */
export function createEnterprise(data: TenantForm) {
  return request<Member>({ url: '/us/members/create-enterprise', method: 'post', data })
}
