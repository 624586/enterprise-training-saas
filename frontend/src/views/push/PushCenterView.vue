<script setup lang="ts">
import { computed, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Megaphone, Plus, RefreshCw } from 'lucide-vue-next'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import StatusBadge from '../../components/ui/StatusBadge.vue'
import EmptyState from '../../components/ui/EmptyState.vue'
import { getCoursePage } from '../../api/course'
import { createPush, getPushPage, getPushProgress, pausePush, resumePush, withdrawPush, retryPush } from '../../api/push'
import { getDepartmentTree, getMemberOptions } from '../../api/user'
import type { Course, Department, MemberOption, PushForm, PushProgress, PushTask } from '../../api/types'
import { useTenantStore } from '../../stores/tenant'

const tenantStore = useTenantStore()
const loading = ref(false)
const tasks = ref<PushTask[]>([])
const total = ref(0)
const pageNo = ref(1)
const pageSize = ref(20)
const courses = ref<Course[]>([])
const coursesLoading = ref(false)
const courseLoadFailed = ref(false)
const departments = ref<Department[]>([])
const members = ref<MemberOption[]>([])
const createVisible = ref(false)
const progressVisible = ref(false)
const creating = ref(false)
const progress = ref<PushProgress | null>(null)
const selectedTaskId = ref('')
const formRef = ref<FormInstance>()
const form = reactive<PushForm>({ title: '', courseId: '', targetType: 1, required: true })
let progressTimer: number | undefined
let metadataRequestId = 0

const rules: FormRules = {
  courseId: [{ required: true, message: '请选择课程', trigger: 'change' }],
  targetType: [{ required: true, message: '请选择推送范围', trigger: 'change' }],
}

const publishedCourses = computed(() => courses.value.filter((course) => course.status === 2))
const departmentOptions = computed(() => {
  const result: Array<{ value: string; label: string }> = []
  const walk = (items: Department[], depth: number) => items.forEach((item) => {
    result.push({ value: String(item.id), label: `${'　'.repeat(depth)}${item.name}` })
    walk(item.children || [], depth + 1)
  })
  walk(departments.value, 0)
  return result
})
const memberOptions = computed(() => members.value.map((member) => ({
  value: String(member.userId),
  label: `${member.name || '未命名'} · ${member.phone || '无手机号'}${member.departmentName ? ` · ${member.departmentName}` : ''}`,
})))

function statusMeta(status: number) {
  if (status === 2) return { label: '已完成', type: 'success' as const }
  if (status === 3) return { label: '失败', type: 'danger' as const }
  if (status === 1) return { label: '执行中', type: 'warning' as const }
  if (status === 4) return { label: '已撤回', type: 'info' as const }
  if (status === 5) return { label: '已暂停', type: 'warning' as const }
  return { label: '待执行', type: 'warning' as const }
}

/** 把 statusMeta 的 Element 类型映射为徽标语义色。 */
function toneOf(status: number): 'positive' | 'caution' | 'danger' | 'neutral' {
  const type = statusMeta(status).type
  if (type === 'success') return 'positive'
  if (type === 'danger') return 'danger'
  if (type === 'warning') return 'caution'
  return 'neutral'
}

function percentage(task: PushTask | PushProgress) {
  return task.total ? Math.round(((task.success + task.fail) / task.total) * 100) : 0
}

// 元数据（课程、部门、员工）各自独立加载：单项失败只让对应下拉项为空，不影响其它选项和任务列表
async function loadMeta() {
  const tenantId = tenantStore.activeTenantId
  const requestId = ++metadataRequestId
  if (!tenantId) {
    courses.value = []
    departments.value = []
    members.value = []
    coursesLoading.value = false
    courseLoadFailed.value = false
    return
  }

  coursesLoading.value = true
  courseLoadFailed.value = false
  try {
    const [coursePage, deptData, memberPage] = await Promise.allSettled([
      getCoursePage({ pageNo: 1, pageSize: 100 }),
      getDepartmentTree(),
      getMemberOptions(tenantId),
    ])
    if (requestId !== metadataRequestId) return
    courses.value = coursePage.status === 'fulfilled' ? coursePage.value.list : []
    courseLoadFailed.value = coursePage.status === 'rejected'
    departments.value = deptData.status === 'fulfilled' ? deptData.value : []
    members.value = memberPage.status === 'fulfilled' ? memberPage.value : []
  } finally {
    if (requestId === metadataRequestId) coursesLoading.value = false
  }
}

async function loadTasks() {
  if (!tenantStore.activeTenantId) { tasks.value = []; total.value = 0; return }
  loading.value = true
  try {
    const page = await getPushPage({ pageNo: pageNo.value, pageSize: pageSize.value })
    tasks.value = page.list
    total.value = page.total
  } finally { loading.value = false }
}

async function refreshAll() {
  await loadMeta()
  await loadTasks()
  ElMessage.success('推送数据已刷新')
}

function openCreate() {
  if (coursesLoading.value) {
    ElMessage.info('课程列表正在加载，请稍后再试')
    return
  }
  if (courseLoadFailed.value) {
    ElMessage.warning('课程加载失败，请刷新后重试')
    return
  }
  if (!publishedCourses.value.length) {
    ElMessage.warning('暂无已发布课程，请先在课程中发布课程。')
    return
  }

  form.title = '课程学习任务'
  form.courseId = String(publishedCourses.value[0].id)
  form.targetType = 1
  form.departmentIds = []
  form.employeeIds = []
  form.deadline = undefined
  form.required = true
  createVisible.value = true
}

async function submitCreate() {
  if (!formRef.value) return
  await formRef.value.validate()
  if (form.targetType === 2 && !form.departmentIds?.length) {
    ElMessage.warning('请选择推送部门')
    return
  }
  if (form.targetType === 3 && !form.employeeIds?.length) {
    ElMessage.warning('请选择至少一名员工')
    return
  }
  creating.value = true
  try {
    const id = await createPush({ ...form, title: form.title?.trim() || '课程学习任务' })
    ElMessage.success('推送任务已创建')
    createVisible.value = false
    await loadTasks()
    await showProgress(String(id))
  } finally { creating.value = false }
}

async function showProgress(id: string) {
  selectedTaskId.value = id
  progressVisible.value = true
  // 首次加载失败时不再启动轮询，错误提示已由请求层给出
  const ok = await refreshProgress()
  if (ok) {
    pollProgress()
  }
}

/**
 * 拉取最新进度并同步到任务列表。
 * @returns 是否成功；失败时保留弹窗中的旧数据，由调用方决定是否继续轮询
 */
async function refreshProgress(): Promise<boolean> {
  if (!selectedTaskId.value) return false
  try {
    progress.value = await getPushProgress(selectedTaskId.value)
  } catch {
    // 请求层已弹出错误提示，这里只保留旧数据并停止本次刷新
    return false
  }
  const index = tasks.value.findIndex((item) => String(item.id) === selectedTaskId.value)
  if (index >= 0 && progress.value) {
    tasks.value[index] = { ...tasks.value[index], ...progress.value }
  }
  return true
}

/** 推送是否已进入终态（完成、失败、撤回、暂停）。终态后无需继续轮询。 */
function isFinalStatus(status: number | undefined) {
  return status === 2 || status === 3 || status === 4 || status === 5
}

/** 每 2 秒刷新一次进度，直到任务进入终态或刷新失败。 */
function pollProgress() {
  window.clearTimeout(progressTimer)
  progressTimer = window.setTimeout(async () => {
    if (!progressVisible.value || !selectedTaskId.value) return
    const ok = await refreshProgress()
    if (!ok) return
    if (isFinalStatus(progress.value?.status)) {
      loadTasks()
      return
    }
    pollProgress()
  }, 2000)
}

function closeProgress() {
  progressVisible.value = false
  window.clearTimeout(progressTimer)
}

async function pauseTask(row: PushTask) {
  await ElMessageBox.confirm(`暂停推送「${row.title}」？`, '暂停任务', { type: 'warning' })
  await pausePush(String(row.id))
  ElMessage.success('任务已暂停')
  await loadTasks()
}

async function resumeTask(row: PushTask) {
  await resumePush(String(row.id))
  ElMessage.success('任务已恢复')
  await loadTasks()
  await showProgress(String(row.id))
}

async function withdrawTask(row: PushTask) {
  await ElMessageBox.confirm(`撤回后未处理员工将不再收到「${row.title}」`, '撤回任务', { type: 'warning' })
  await withdrawPush(String(row.id))
  ElMessage.success('任务已撤回')
  await loadTasks()
}

async function retryTask(row: PushTask) {
  const count = await retryPush(String(row.id))
  ElMessage.success(count > 0 ? `已重新投递 ${count} 条明细` : '没有待重推明细')
  await loadTasks()
}

function onPageChange(value: number) { pageNo.value = value; loadTasks() }
// 初始化与企业切换时统一走 reloadAll，并兜底捕获异常，避免未处理的 Promise 错误
async function reloadAll() {
  await loadMeta()
  await loadTasks()
}
onMounted(() => { reloadAll().catch(() => undefined) })
onUnmounted(() => window.clearTimeout(progressTimer))
watch(() => tenantStore.activeTenantId, () => {
  pageNo.value = 1
  reloadAll().catch(() => undefined)
})
</script>


<template>
  <div class="flex flex-col gap-10">
    <PageHeader title="推送" description="将已发布课程指派给全员、指定部门或员工名单，创建后实时查看异步执行进度。">
      <template #actions>
        <el-button :icon="RefreshCw" @click="refreshAll">刷新</el-button>
        <el-button type="primary" :icon="Plus" :disabled="!tenantStore.activeTenantId" @click="openCreate">创建推送</el-button>
      </template>
    </PageHeader>

    <section class="grid gap-x-10 gap-y-6 rounded-[18px] bg-surface p-6 sm:grid-cols-[1fr_auto_auto] sm:items-center">
      <div class="flex items-start gap-4">
        <span class="grid size-10 shrink-0 place-items-center rounded-[12px] bg-accent-soft text-accent">
          <Megaphone :size="18" :stroke-width="1.8" />
        </span>
        <div>
          <p class="text-[15px] font-semibold text-ink">推送即指派</p>
          <p class="mt-1 text-sm leading-relaxed text-ink-2">任务创建后，系统会为目标员工生成课程学习任务，并异步写入课表。</p>
        </div>
      </div>
      <div class="sm:border-l sm:border-divider sm:pl-10">
        <p class="text-[13px] text-ink-2">已发布课程</p>
        <p class="mt-1 text-[24px] font-semibold tabular-nums text-ink">{{ publishedCourses.length }}</p>
      </div>
      <div class="sm:border-l sm:border-divider sm:pl-10">
        <p class="text-[13px] text-ink-2">可触达员工</p>
        <p class="mt-1 text-[24px] font-semibold tabular-nums text-ink">{{ members.length }}</p>
      </div>
    </section>

    <SurfacePanel title="推送任务" :description="`共 ${total} 个任务`">
      <EmptyState v-if="!tenantStore.activeTenantId" title="请先选择企业" description="选择企业后才能创建推送任务。" />
      <div v-else v-loading="loading" class="-mx-2">
        <el-table v-if="tasks.length" :data="tasks" empty-text="还没有推送任务">
          <el-table-column label="任务" min-width="220">
            <template #default="{ row }">
              <p class="truncate text-[14px] font-medium text-ink">{{ row.title }}</p>
              <p class="text-xs text-ink-3">课程 ID {{ row.courseId }}</p>
            </template>
          </el-table-column>
          <el-table-column label="目标" width="110">
            <template #default="{ row }">
              <StatusBadge tone="neutral">{{ row.targetType === 1 ? '全员' : row.targetType === 2 ? '部门' : '名单' }}</StatusBadge>
            </template>
          </el-table-column>
          <el-table-column label="执行进度" min-width="230">
            <template #default="{ row }">
              <div class="flex items-center gap-3">
                <el-progress class="flex-1" :percentage="percentage(row)" :stroke-width="6" :show-text="false" />
                <span class="w-20 text-right text-xs tabular-nums text-ink-2">{{ row.success + row.fail }} / {{ row.total }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <StatusBadge :tone="toneOf(row.status)">{{ statusMeta(row.status).label }}</StatusBadge>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="创建时间" width="180">
            <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ row.createTime }}</span></template>
          </el-table-column>
          <el-table-column label="操作" width="260">
            <template #default="{ row }">
              <div class="flex items-center gap-1">
                <el-button text type="primary" @click="showProgress(String(row.id))">进度</el-button>
                <el-button v-if="row.status === 0 || row.status === 1" text @click="pauseTask(row)">暂停</el-button>
                <el-button v-if="row.status === 5" text type="primary" @click="resumeTask(row)">恢复</el-button>
                <el-button v-if="row.status === 2 || row.status === 3" text type="primary" @click="retryTask(row)">重推</el-button>
                <el-button v-if="row.status !== 2 && row.status !== 4" text type="danger" @click="withdrawTask(row)">撤回</el-button>
              </div>
            </template>
          </el-table-column>
        </el-table>
        <EmptyState v-else title="还没有推送任务" description="选择已发布课程，指派给全员、部门或指定员工。">
          <template #action>
            <el-button type="primary" :icon="Plus" @click="openCreate">创建推送</el-button>
          </template>
        </EmptyState>

        <el-pagination v-if="total > pageSize" layout="prev, pager, next, total" :total="total" :page-size="pageSize" :current-page="pageNo" class="mt-4" @current-change="onPageChange" />
      </div>
    </SurfacePanel>

    <el-dialog v-model="createVisible" title="创建培训推送" width="620px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <el-form-item label="任务名称">
          <el-input v-model="form.title" placeholder="例如：信息安全必修课" />
        </el-form-item>
        <el-form-item label="选择课程" prop="courseId">
          <el-select v-model="form.courseId" placeholder="请选择已发布课程" filterable class="w-full">
            <el-option v-for="course in publishedCourses" :key="course.id" :value="String(course.id)" :label="course.name" />
          </el-select>
          <p v-if="!publishedCourses.length" class="mt-2 text-xs text-ink-3">暂无已发布课程，请先在课程中发布课程。</p>
        </el-form-item>
        <el-form-item label="推送范围" prop="targetType">
          <el-radio-group v-model="form.targetType">
            <el-radio-button :value="1">全员</el-radio-button>
            <el-radio-button :value="2">指定部门</el-radio-button>
            <el-radio-button :value="3">员工名单</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.targetType === 2" label="选择部门">
          <el-select v-model="form.departmentIds" multiple clearable collapse-tags collapse-tags-tooltip placeholder="可多选部门，清空则取消选择" filterable class="w-full">
            <el-option v-for="item in departmentOptions" :key="item.value" :value="item.value" :label="item.label" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.targetType === 3" label="选择员工">
          <el-select v-model="form.employeeIds" multiple filterable placeholder="可搜索并多选员工" class="w-full">
            <el-option v-for="item in memberOptions" :key="item.value" :value="item.value" :label="item.label" />
          </el-select>
        </el-form-item>
        <div class="grid grid-cols-2 gap-x-4 max-sm:grid-cols-1">
          <el-form-item label="完成期限">
            <el-date-picker v-model="form.deadline" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="可不设置" class="w-full" />
          </el-form-item>
          <el-form-item label="学习要求">
            <el-switch v-model="form.required" active-text="必学" inactive-text="选学" />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" :disabled="!publishedCourses.length" @click="submitCreate">创建推送</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="progressVisible" title="推送执行进度" width="480px" @closed="closeProgress">
      <div v-if="progress" class="flex flex-col items-center gap-6">
        <el-progress type="dashboard" :percentage="percentage(progress)" :width="160" :stroke-width="8" />
        <dl class="grid w-full grid-cols-2 gap-3">
          <div class="rounded-[12px] bg-canvas p-4">
            <dt class="text-xs text-ink-2">目标员工</dt>
            <dd class="mt-1 text-[20px] font-semibold tabular-nums text-ink">{{ progress.total }}</dd>
          </div>
          <div class="rounded-[12px] bg-canvas p-4">
            <dt class="text-xs text-ink-2">成功</dt>
            <dd class="mt-1 text-[20px] font-semibold tabular-nums text-positive">{{ progress.success }}</dd>
          </div>
          <div class="rounded-[12px] bg-canvas p-4">
            <dt class="text-xs text-ink-2">失败</dt>
            <dd class="mt-1 text-[20px] font-semibold tabular-nums text-danger">{{ progress.fail }}</dd>
          </div>
          <div class="rounded-[12px] bg-canvas p-4">
            <dt class="text-xs text-ink-2">待处理</dt>
            <dd class="mt-1 text-[20px] font-semibold tabular-nums text-ink">{{ progress.pending }}</dd>
          </div>
        </dl>
        <StatusBadge :tone="toneOf(progress.status)">{{ statusMeta(progress.status).label }}</StatusBadge>
      </div>
      <template #footer>
        <el-button @click="closeProgress">关闭</el-button>
        <el-button type="primary" @click="refreshProgress">立即刷新</el-button>
      </template>
    </el-dialog>
  </div>
</template>
