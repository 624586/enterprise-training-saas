import { request } from './http'
import type { PageDTO, PageQuery, PushForm, PushProgress, PushTask } from './types'

// 推送域：创建推送任务、查询进度，以及暂停、恢复、撤回与失败重推

/** 分页查询推送任务。 */
export function getPushPage(params: PageQuery) {
  return request<PageDTO<PushTask>>({ url: '/push/tasks/page', method: 'get', params })
}

/** 创建推送任务，异步分发给目标员工。 */
export function createPush(data: PushForm) {
  return request<string>({ url: '/push/tasks', method: 'post', data })
}

/** 推送进度：总数、成功、失败、待处理与完成率。 */
export function getPushProgress(id: string) {
  return request<PushProgress>({ url: `/push/tasks/${id}/progress`, method: 'get' })
}

/** 暂停推送任务。 */
export function pausePush(id: string) {
  return request<void>({ url: `/push/tasks/${id}/pause`, method: 'put' })
}

/** 恢复已暂停的推送任务。 */
export function resumePush(id: string) {
  return request<void>({ url: `/push/tasks/${id}/resume`, method: 'put' })
}

/** 撤回推送任务，未处理的明细不再投递。 */
export function withdrawPush(id: string) {
  return request<void>({ url: `/push/tasks/${id}/withdraw`, method: 'put' })
}

/** 重推失败与待处理的明细，返回重推的条数。 */
export function retryPush(id: string) {
  return request<number>({ url: `/push/tasks/${id}/retry`, method: 'post' })
}
