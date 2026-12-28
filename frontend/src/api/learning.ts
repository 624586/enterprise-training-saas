import { request } from './http'
import type { Lesson } from './types'

// 学习域：我的课表与学习记录

/** 我的课表。 */
export function getMyLessons() {
  return request<Lesson[]>({ url: '/ls/lessons/my', method: 'get' })
}

/** 单个课表项详情。 */
export function getLesson(id: string) {
  return request<Lesson>({ url: `/ls/lessons/${id}`, method: 'get' })
}

/** 上报学习进度。 */
export function reportLearningRecord(data: {
  lessonId: string
  sectionId: string
  moment: number
  duration: number
  finished: boolean
}) {
  return request<void>({ url: '/ls/learning-records', method: 'post', data })
}
