import { request } from './http'
import type { Certificate, ExamForm, ExamRecord, ExamResult, ExamTake, PageDTO, PageQuery, Question, QuestionForm } from './types'

// 考试域：证书查询（证书由正式考试通过后自动签发）

/** 我的证书列表。 */
export function getMyCertificates() {
  return request<Certificate[]>({ url: '/es/certificates/my', method: 'get' })
}

/** 证书详情。 */
export function getCertificate(id: string) {
  return request<Certificate>({ url: `/es/certificates/${id}`, method: 'get' })
}

/** 题库分页。 */
export function getQuestionPage(params: PageQuery) {
  return request<PageDTO<Question>>({ url: '/es/questions/page', method: 'get', params })
}

/** 新增题目。 */
export function createQuestion(data: QuestionForm) {
  return request<string>({ url: '/es/questions', method: 'post', data })
}

/** 获取题目编辑内容（含答案与解析，仅供管理端编辑使用）。 */
export function getQuestionForEditing(id: string) {
  return request<QuestionForm>({ url: `/es/questions/${id}/authoring`, method: 'get' })
}

/** 修改题库题目。 */
export function updateQuestion(id: string, data: QuestionForm) {
  return request<boolean>({ url: `/es/questions/${id}`, method: 'put', data })
}

/** 创建考试并绑定小节。 */
export function createExam(data: ExamForm) {
  return request<string>({ url: '/es/exams', method: 'post', data })
}

/** 更新考试题目组成与考试时长。 */
export function updateExam(id: string, data: Pick<ExamForm, 'name' | 'duration' | 'questionIds'>) {
  return request<boolean>({ url: `/es/exams/${id}`, method: 'put', data })
}

/** 按小节获取考试题目（不含答案）。 */
export function getExamBySection(sectionId: string) {
  return request<ExamTake>({ url: `/es/exams/section/${sectionId}`, method: 'get' })
}

/** 组卷编辑页按小节读取考试配置；尚未创建试卷时返回 null。 */
export function getExamForAuthoring(sectionId: string) {
  return request<ExamTake | null>({ url: `/es/exams/section/${sectionId}/authoring`, method: 'get' })
}

/** 提交答卷并返回批阅结果。 */
export function submitExam(examId: string, data: { duration: number; details: Array<{ questionId: string; answer: string }> }) {
  return request<ExamResult[]>({ url: `/es/exams/${examId}/submit`, method: 'post', data })
}

/** 我的考试记录分页。 */
export function getMyExamRecords(params: PageQuery) {
  return request<PageDTO<ExamRecord>>({ url: '/es/exams/records/my', method: 'get', params })
}

/** 查看某次考试的逐题批阅结果。 */
export function getExamRecordDetail(id: string) {
  return request<ExamResult[]>({ url: `/es/exams/records/${id}`, method: 'get' })
}
