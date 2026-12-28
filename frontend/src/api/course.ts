import { request } from './http'
import type { Chapter, ChapterForm, Course, CourseDetail, CourseForm, PageDTO, PageQuery, Section, SectionForm } from './types'

// 课程域：课程、章节、小节三级结构的增删改查，以及课程的发布与下架

/** 分页查询课程。 */
export function getCoursePage(params: PageQuery) {
  return request<PageDTO<Course>>({ url: '/cs/courses/page', method: 'get', params })
}

/** 课程详情，包含章节与小节。 */
export function getCourse(id: string) {
  return request<CourseDetail>({ url: `/cs/courses/${id}`, method: 'get' })
}

/** 创建课程，初始为草稿状态。 */
export function createCourse(data: CourseForm) {
  return request<string>({ url: '/cs/courses', method: 'post', data })
}

/** 编辑课程。 */
export function updateCourse(id: string, data: CourseForm) {
  return request<boolean>({ url: `/cs/courses/${id}`, method: 'put', data })
}

/** 发布课程，发布后员工可见。 */
export function publishCourse(id: string) {
  return request<void>({ url: `/cs/courses/${id}/publish`, method: 'put' })
}

/** 下架课程。 */
export function unpublishCourse(id: string) {
  return request<boolean>({ url: `/cs/courses/${id}/unpublish`, method: 'put' })
}

/** 删除课程，已发布的课程需要先下架。 */
export function deleteCourse(id: string) {
  return request<boolean>({ url: `/cs/courses/${id}`, method: 'delete' })
}

/** 创建章节。 */
export function createChapter(data: ChapterForm) {
  return request<string>({ url: '/cs/chapters', method: 'post', data })
}

/** 编辑章节。 */
export function updateChapter(id: string, data: ChapterForm) {
  return request<boolean>({ url: `/cs/chapters/${id}`, method: 'put', data })
}

/** 删除章节，章节下仍有小节时不允许删除。 */
export function deleteChapter(id: string) {
  return request<boolean>({ url: `/cs/chapters/${id}`, method: 'delete' })
}

/** 查询课程下的章节列表。 */
export function getChapters(courseId: string) {
  return request<Chapter[]>({ url: '/cs/chapters', method: 'get', params: { courseId } })
}

/** 创建小节。 */
export function createSection(data: SectionForm) {
  return request<string>({ url: '/cs/sections', method: 'post', data })
}

/** 编辑小节。 */
export function updateSection(id: string, data: SectionForm) {
  return request<boolean>({ url: `/cs/sections/${id}`, method: 'put', data })
}

/** 删除小节。 */
export function deleteSection(id: string) {
  return request<boolean>({ url: `/cs/sections/${id}`, method: 'delete' })
}

/** 查询章节下的小节列表。 */
export function getSections(chapterId: string) {
  return request<Section[]>({ url: '/cs/sections', method: 'get', params: { chapterId } })
}
