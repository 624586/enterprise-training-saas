export interface R<T> {
  code: number
  msg: string
  data: T
}

export interface PageDTO<T> {
  total: number
  pages: number
  list: T[]
}

export interface PageQuery {
  pageNo?: number
  pageSize?: number
}

export type PlatformRole = 'NONE' | 'PLATFORM_OPS' | 'PLATFORM_ADMIN'

export interface TenantAccess {
  tenantId: string
  tenantName: string
  tenantCode: string
  tenantLogo?: string
  tenantStatus: number
  expireTime?: string
  roleId?: string
  roleCode: string
  roleName: string
  realm: 'admin' | 'employee'
}

export interface AccessContext {
  userId: string
  name: string
  defaultRealm: 'admin' | 'employee' | 'onboarding'
  defaultTenantId?: string
  platformRole: PlatformRole
  roles: Role[]
  tenants: TenantAccess[]
}

export interface LoginResult extends AccessContext {
  token: string
  realm: 'admin' | 'employee' | 'onboarding'
}

export interface Tenant {
  id: string
  name: string
  code: string
  logo?: string
  domain?: string
  contactName?: string
  contactPhone?: string
  status: number
  expireTime?: string
  createTime?: string
}

export interface TenantPointsSummary {
  tenantId: string
  totalPoints: string
}

export interface TenantForm {
  name: string
  code: string
  logo?: string
  domain?: string
  contactName?: string
  contactPhone?: string
  expireTime?: string
}

export interface InviteCode {
  id: string
  tenantId: string
  code: string
  departmentId?: string
  roleId?: string
  maxTimes: number
  usedTimes: number
  expireTime?: string
  status: number
}

export interface Department {
  id: string
  parentId: string
  name: string
  sort: number
  children: Department[]
}

export interface DepartmentForm {
  parentId?: string
  name: string
  sort?: number
}

export interface Member {
  id: string
  tenantId: string
  userId: string
  departmentId?: string
  roleId?: string
  status: number
  joinTime?: string
}

export interface MemberForm {
  departmentId?: string
  roleId?: string
  employeeNo?: string
  status?: number
}

export interface MemberImportItem {
  name: string
  phone: string
  password?: string
  departmentId?: string
  roleId?: string
  employeeNo?: string
  status?: number
}

export interface MemberImportResult {
  total: number
  success: number
  skipped: number
  failed: number
  errors: string[]
}

export interface Course {
  id: string
  name: string
  coverUrl?: string
  intro?: string
  status: number
  publishTime?: string
  createTime?: string
}

export interface Section {
  id: string
  chapterId: string
  name: string
  type: number
  videoUrl?: string
  duration: number
  sort: number
}

export interface Chapter {
  id: string
  name: string
  sort: number
  sections: Section[]
}

export interface CourseDetail extends Course {
  chapters: Chapter[]
}

export interface CourseForm {
  name: string
  coverUrl?: string
  intro?: string
}

export interface ChapterForm {
  courseId: string
  name: string
  sort?: number
}

export interface SectionForm {
  courseId: string
  chapterId: string
  name: string
  type: number
  videoUrl?: string
  duration?: number
  sort?: number
}

export interface PushTask {
  id: string
  title: string
  courseId: string
  targetType: number
  total: number
  success: number
  fail: number
  status: number
  deadline?: string
  createTime?: string
}

export interface PushProgress {
  taskId: string
  total: number
  success: number
  fail: number
  pending: number
  withdrawn?: number
  completionRate?: number
  status: number
}

export interface PushForm {
  title?: string
  courseId: string
  targetType: number
  departmentIds?: string[]
  employeeIds?: string[]
  deadline?: string
  required: boolean
}

export interface UserInfo {
  id: string
  phone?: string
  name?: string
  icon?: string
  status: number
}

export interface MemberOption {
  userId: string
  name: string
  phone: string
  departmentId?: string
  departmentName?: string
}

export interface Role {
  id: string
  name: string
  code: string
  description?: string
  permissionIds?: string[]
}

export interface CourseCompletion {
  courseId: string
  courseName: string
  assignedCount: number
  completedCount: number
  completionRate: number
}

export interface DepartmentCompletion {
  departmentId?: string
  departmentName: string
  totalMembers: number
  activeMembers: number
  assignedCount: number
  completedCount: number
  completionRate: number
}

export interface CompletionReport {
  totalAssignments: number
  completedAssignments: number
  inProgressAssignments: number
  overdueAssignments: number
  completionRate: number
  byCourse: CourseCompletion[]
  byDepartment: DepartmentCompletion[]
}

export interface EmployeeProgress {
  userId: string
  name: string
  departmentId?: string
  departmentName?: string
  assignedCount: number
  completedCount: number
  inProgressCount: number
  completionRate: number
  lastLearnTime?: string
}

export interface ScoreDistribution {
  bucket: string
  count: number
}

export interface QuestionAccuracy {
  questionId: string
  questionName?: string
  total: number
  correctCount: number
  accuracy: number
}

export interface ExamStatistics {
  totalRecords: number
  participantCount: number
  passCount: number
  passRate: number
  averageScore: number
  correctRate: number
  scoreDistribution: ScoreDistribution[]
  questionAccuracy: QuestionAccuracy[]
}

export interface TenantDashboard {
  totalMembers: number
  activeMembers: number
  totalAssignments: number
  completedAssignments: number
  inProgressAssignments: number
  overdueAssignments: number
  completionRate: number
  totalLearningDuration: number
  examRecords: number
  examParticipants: number
  examPassRate: number
  examAverageScore: number
  examCorrectRate: number
  totalPoints: number | string | null
  courseCompletion: CourseCompletion[]
  departmentCompletion: DepartmentCompletion[]
}

export interface Lesson {
  id: string
  courseId: string
  courseName?: string
  courseCoverUrl?: string
  source: number
  status: number
  deadline?: string
  learnedSections: number
  latestSectionId?: string
  latestLearnTime?: string
}

export interface Certificate {
  id: string
  examRecordId?: string
  name: string
  url?: string
  issueTime?: string
}

export interface ExchangeCode {
  id: string
  tenantId?: string
  code: string
  targetId?: string
  status: number
  usedTenantId?: string
  usedTime?: string
  expireTime?: string
  createTime?: string
}

export interface PlatformDashboard {
  totalTenants: number
  activeTenants: number
  trialTenants: number
  disabledTenants: number
  expiringSoonTenants: number
  totalRevenue: number
  currentMonthRevenue: number
  platformOperatorCount: number
}

export interface EnterpriseApplication {
  id: string
  applicantUserId: string
  applicantName?: string
  applicantPhone?: string
  companyName: string
  companyCode: string
  contactName: string
  contactPhone: string
  industry?: string
  employeeScale?: string
  city?: string
  address?: string
  socialCreditCode?: string
  remark?: string
  status: number
  rejectReason?: string
  tenantId?: string
  reviewTime?: string
  createTime?: string
}

export interface EnterpriseApplyForm {
  name: string
  phone: string
  password: string
  companyName: string
  companyCode: string
  contactName: string
  contactPhone: string
  industry: string
  employeeScale: string
  city: string
  address: string
  socialCreditCode?: string
  remark?: string
}

export interface EnterpriseCompanyForm {
  companyName: string
  companyCode: string
  contactName: string
  contactPhone: string
  industry: string
  employeeScale: string
  city: string
  address: string
  socialCreditCode?: string
  remark?: string
}

export interface EmployeeRegisterForm {
  name: string
  phone: string
  password: string
  inviteCode: string
}

export interface PlatformUser {
  id: string
  phone: string
  name: string
  status: number
  platformRole: PlatformRole
  createTime?: string
}

export interface PlatformAuditLog {
  id: string
  tenantId?: string | null
  operatorId: string
  operatorRole: PlatformRole
  action: string
  resourceType: string
  resourceId?: string | null
  /** 0处理中 1成功 2失败。 */
  status: number
  summary: string
  createTime?: string
}

export interface Plan {
  id: string
  name: string
  minSeats: number
  maxSeats: number
  price: number
  months: number
  features?: string
  status: number
}

export interface SubscriptionInfo {
  id: string
  tenantId: string
  planId: string
  seats: number
  pendingSeats?: number | null
  pendingSeatsEffectiveAt?: string | null
  startTime?: string
  endTime?: string
  status: number
}

export interface Bill {
  id: string
  orderId?: string
  subscriptionId?: string
  amount: number
  discountAmount: number
  pointsDeduction: number
  payAmount: number
  status: number
  payTime?: string
  createTime?: string
}

export interface TenantCoupon {
  id: string
  couponId: string
  name: string
  type: number
  discount: number
  threshold: number
  status: number
  beginTime?: string
  endTime?: string
}

export interface InvoiceApplication {
  id: string
  tenantId: string
  tenantName?: string
  billId: string
  applicantId?: string
  invoiceTitle: string
  taxNumber?: string
  status: number
  invoiceNumber?: string
  downloadUrl?: string
  rejectReason?: string
  appliedTime?: string
  handledTime?: string
  createTime?: string
}

export interface SeatUsage {
  seats: number
  usedSeats: number
  remainingSeats: number
  status?: number
}

export interface SeatPricing {
  unitPricePerYear: number
  minSeats: number
  maxSeats: number
}

export interface Question {
  id: string
  name: string
  type: number
  score: number
  options?: string[]
}

export interface QuestionForm {
  name: string
  type: number
  difficulty: number
  score: number
  options: string[]
  answer: string
  analysis?: string
}

export interface ExamForm {
  courseId: string
  sectionId: string
  name: string
  type: number
  duration: number
  questionIds: string[]
}

export interface ExamQuestion {
  id: string
  name: string
  type: number
  score: number
  options?: string[]
}

export interface ExamTake {
  id: string
  name: string
  type?: number
  totalScore: number
  duration: number
  questionIds?: string[]
  questions: ExamQuestion[]
}

export interface ExamResult {
  questionId: string
  name: string
  type: number
  options?: string[]
  userAnswer?: string
  correctAnswer?: string
  analysis?: string
  correct: boolean
  score: number
}

export interface ExamRecord {
  id: string
  examId: string
  examName?: string
  score: number
  totalScore: number
  duration: number
  commitTime?: string
  status: number
}

export interface InboxMessage {
  id: string
  title: string
  content: string
  type: number
  readFlag: number
  createTime?: string
}

export interface Notice {
  id: string
  title: string
  content?: string
  targetType: number
  createBy?: string
  createTime?: string
  updateTime?: string
}

export interface ReminderResult {
  type: number
  total: number
}

export interface MediaFile {
  id: string
  name: string
  url: string
  playbackUrl?: string
  transcodeStatus?: string
  type?: string
  size?: number
  duration?: number
}
