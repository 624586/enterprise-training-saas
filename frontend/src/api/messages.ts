import { request } from './http'
import type { InboxMessage, Notice, PageDTO, PageQuery, ReminderResult } from './types'

export interface MessageQuery extends PageQuery {
  type?: number
  readFlag?: number
  keyword?: string
}

/** 当前员工收到的站内信。 */
export function getMessagePage(params: MessageQuery) {
  return request<PageDTO<InboxMessage>>({ url: '/ms/messages/page', method: 'get', params })
}

/** 当前员工的未读消息数。 */
export function getUnreadMessageCount() {
  return request<number | string>({ url: '/ms/messages/unread/count', method: 'get' })
}

/** 读取当前员工的一条消息。 */
export function getMessage(id: string) {
  return request<InboxMessage>({ url: `/ms/messages/${id}`, method: 'get' })
}

/** 标记一条消息已读。 */
export function markMessageRead(id: string) {
  return request<boolean>({ url: `/ms/messages/${id}/read`, method: 'put' })
}

/** 将当前员工的全部消息标记为已读。 */
export function markAllMessagesRead() {
  return request<number>({ url: '/ms/messages/read-all', method: 'put' })
}

/** 企业公告分页。 */
export function getNoticePage(params: PageQuery) {
  return request<PageDTO<Notice>>({ url: '/ms/notices/page', method: 'get', params })
}

/** 发布企业公告。 */
export function createNotice(data: { title: string; content: string; targetType: number; employeeIds?: string[] }) {
  return request<string>({ url: '/ms/notices', method: 'post', data })
}

/** 向员工发送学习或考试提醒。 */
export function sendReminder(data: {
  type: number
  targetType: number
  departmentId?: string
  employeeIds?: string[]
  title?: string
  content?: string
}) {
  return request<ReminderResult>({ url: '/ms/notices/remind', method: 'post', data })
}
