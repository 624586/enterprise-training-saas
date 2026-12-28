<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight, Blocks, Plus } from 'lucide-vue-next'
import { getCoursePage } from '../api/course'
import { getTenantDashboard } from '../api/data'
import { getPushPage } from '../api/push'
import type { Course, PushTask, TenantDashboard } from '../api/types'
import { useTenantStore } from '../stores/tenant'
import PageHeader from '../components/ui/PageHeader.vue'
import SurfacePanel from '../components/ui/SurfacePanel.vue'
import StatusBadge from '../components/ui/StatusBadge.vue'
import EmptyState from '../components/ui/EmptyState.vue'
import LoadingState from '../components/ui/LoadingState.vue'

const router = useRouter()
const tenantStore = useTenantStore()
const loading = ref(false)
const dashboard = ref<TenantDashboard | null>(null)
const courses = ref<Course[]>([])
const pushes = ref<PushTask[]>([])

/** 接口全部失败或尚未选择企业时使用的空数据，保证页面结构始终完整。 */
const emptyDashboard = (): TenantDashboard => ({
  totalMembers: 0,
  activeMembers: 0,
  totalAssignments: 0,
  completedAssignments: 0,
  inProgressAssignments: 0,
  overdueAssignments: 0,
  completionRate: 0,
  totalLearningDuration: 0,
  examRecords: 0,
  examParticipants: 0,
  examPassRate: 0,
  examAverageScore: 0,
  examCorrectRate: 0,
  totalPoints: 0,
  courseCompletion: [],
  departmentCompletion: [],
})

const data = computed(() => dashboard.value || emptyDashboard())
const learningHours = computed(() => Math.round(data.value.totalLearningDuration / 3600))
const subtitle = computed(() => {
  const tenant = tenantStore.currentTenant
  if (!tenant) return '先创建或加入企业，再开始培训运营。'
  return `${tenant.name}，近 7 天的培训执行情况。`
})

/** 执行管线：从派出到测验，每一段的真实数量。 */
const pipeline = computed(() => [
  { label: '已派出', value: data.value.totalAssignments },
  { label: '学习中', value: data.value.inProgressAssignments },
  { label: '已完成', value: data.value.completedAssignments },
  { label: '已测验', value: data.value.examParticipants },
])

/** 管线进度条宽度以“已派出”为基数，避免除零。 */
const pipelineMax = computed(() => Math.max(data.value.totalAssignments, 1))
const pipelineWidth = (value: number) => `${Math.min(100, Math.round((value / pipelineMax.value) * 100))}%`

/** 推送状态到标签语义的映射。 */
function pushStatus(status: number): { text: string; tone: 'positive' | 'danger' | 'caution' | 'neutral' } {
  if (status === 2) return { text: '完成', tone: 'positive' }
  if (status === 3) return { text: '失败', tone: 'danger' }
  if (status === 1) return { text: '执行中', tone: 'caution' }
  if (status === 4) return { text: '已撤回', tone: 'neutral' }
  return { text: '待执行', tone: 'caution' }
}

function pushPercent(task: PushTask) {
  return task.total ? Math.round(((task.success + task.fail) / task.total) * 100) : 0
}

/**
 * 加载概览数据。三个接口并行请求，任一失败只影响对应区域，其余区域仍正常展示。
 */
async function load() {
  if (!tenantStore.activeTenantId) {
    dashboard.value = emptyDashboard()
    courses.value = []
    pushes.value = []
    return
  }
  loading.value = true
  try {
    const [dashboardResult, courseResult, pushResult] = await Promise.allSettled([
      getTenantDashboard(7),
      getCoursePage({ pageNo: 1, pageSize: 4 }),
      getPushPage({ pageNo: 1, pageSize: 4 }),
    ])
    dashboard.value = dashboardResult.status === 'fulfilled' ? dashboardResult.value : emptyDashboard()
    courses.value = courseResult.status === 'fulfilled' ? courseResult.value.list : []
    pushes.value = pushResult.status === 'fulfilled' ? pushResult.value.list : []
  } finally {
    loading.value = false
  }
}

onMounted(load)
watch(() => tenantStore.activeTenantId, load)
</script>

<template>
  <div class="flex flex-col gap-10">
    <PageHeader title="概览" :description="subtitle">
      <template #actions>
        <el-button :icon="Blocks" @click="router.push('/admin/courses')">课程</el-button>
        <el-button type="primary" :icon="Plus" :disabled="!tenantStore.activeTenantId" @click="router.push('/admin/push')">发起培训</el-button>
      </template>
    </PageHeader>

    <LoadingState v-if="loading && !dashboard" />

    <template v-else>
      <!-- 关键数据：一行排开，数字是主角，没有卡片与图标 -->
      <section aria-label="培训关键数据" class="grid grid-cols-2 gap-x-10 gap-y-8 lg:grid-cols-5">
        <div>
          <p class="text-[13px] text-ink-2">已派出</p>
          <p class="mt-2 text-[40px] font-semibold leading-none tracking-[-0.02em] tabular-nums text-ink">{{ data.totalAssignments }}</p>
          <p class="mt-2 text-[13px] text-ink-3">员工课程任务</p>
        </div>
        <div>
          <p class="text-[13px] text-ink-2">学习中</p>
          <p class="mt-2 text-[40px] font-semibold leading-none tracking-[-0.02em] tabular-nums text-ink">{{ data.inProgressAssignments }}</p>
          <p class="mt-2 text-[13px] text-ink-3">{{ data.activeMembers }} 人近期活跃</p>
        </div>
        <div>
          <p class="text-[13px] text-ink-2">已完成</p>
          <p class="mt-2 text-[40px] font-semibold leading-none tracking-[-0.02em] tabular-nums text-ink">{{ data.completedAssignments }}</p>
          <p class="mt-2 text-[13px] text-ink-3">累计学习 {{ learningHours }} 小时</p>
        </div>
        <div>
          <p class="text-[13px] text-ink-2">完成率</p>
          <p class="mt-2 text-[40px] font-semibold leading-none tracking-[-0.02em] tabular-nums text-accent">{{ data.completionRate }}%</p>
          <p class="mt-2 text-[13px] text-ink-3">{{ data.overdueAssignments }} 个任务已过期</p>
        </div>
        <div>
          <p class="text-[13px] text-ink-2">企业总积分</p>
          <p class="mt-2 text-[40px] font-semibold leading-none tracking-[-0.02em] tabular-nums text-accent">{{ data.totalPoints ?? '—' }}</p>
          <p class="mt-2 text-[13px] text-ink-3">员工已完成学习任务合计</p>
        </div>
      </section>

      <!-- 执行管线：每段用一条细进度条表示相对数量 -->
      <SurfacePanel title="培训执行管线" :description="`测验通过率 ${data.examPassRate}%，平均分 ${data.examAverageScore || 0}`">
        <ol class="grid gap-6 md:grid-cols-4">
          <li v-for="stage in pipeline" :key="stage.label" class="min-w-0">
            <div class="flex items-baseline justify-between gap-3">
              <span class="text-sm text-ink-2">{{ stage.label }}</span>
              <span class="text-lg font-semibold tabular-nums text-ink">{{ stage.value }}</span>
            </div>
            <div class="mt-3 h-1 overflow-hidden rounded-full bg-divider">
              <div class="h-full rounded-full bg-accent transition-[width] duration-[240ms] ease-[cubic-bezier(0.25,0.1,0.25,1)]" :style="{ width: pipelineWidth(stage.value) }" />
            </div>
          </li>
        </ol>
      </SurfacePanel>

      <div class="grid gap-8 lg:grid-cols-[1.4fr_1fr]">
        <SurfacePanel title="最近课程" description="最近创建的课程">
          <template #actions>
            <el-button text type="primary" @click="router.push('/admin/courses')">全部课程<ArrowRight :size="14" :stroke-width="2" class="ml-1" /></el-button>
          </template>
          <ul v-if="courses.length" class="divide-y divide-divider">
            <li v-for="course in courses" :key="course.id">
              <button type="button" class="flex w-full items-center gap-4 py-3.5 text-left transition-colors hover:text-accent" @click="router.push(`/admin/courses/${course.id}`)">
                <span class="min-w-0 flex-1">
                  <span class="block truncate text-[14px] font-medium text-ink">{{ course.name }}</span>
                  <span class="block truncate text-xs text-ink-3">{{ course.intro || '暂无课程简介' }}</span>
                </span>
                <StatusBadge :tone="course.status === 2 ? 'positive' : 'neutral'">{{ course.status === 2 ? '已发布' : '草稿' }}</StatusBadge>
              </button>
            </li>
          </ul>
          <EmptyState v-else title="还没有课程" description="创建课程并添加视频与测验，之后即可向员工推送。">
            <template #action>
              <el-button type="primary" :icon="Plus" @click="router.push('/admin/courses')">创建课程</el-button>
            </template>
          </EmptyState>
        </SurfacePanel>

        <SurfacePanel title="推送记录" description="最近的培训推送与执行进度">
          <template #actions>
            <el-button text type="primary" @click="router.push('/admin/push')">推送中心<ArrowRight :size="14" :stroke-width="2" class="ml-1" /></el-button>
          </template>
          <ul v-if="pushes.length" class="divide-y divide-divider">
            <li v-for="task in pushes" :key="task.id">
              <button type="button" class="flex w-full items-center gap-4 py-3.5 text-left transition-colors hover:text-accent" @click="router.push('/admin/push')">
                <span class="min-w-0 flex-1">
                  <span class="block truncate text-[14px] font-medium text-ink">{{ task.title }}</span>
                  <span class="block text-xs text-ink-3 tabular-nums">{{ task.createTime }}</span>
                </span>
                <span class="w-16 text-right text-xs tabular-nums text-ink-2">{{ pushPercent(task) }}%</span>
                <StatusBadge :tone="pushStatus(task.status).tone">{{ pushStatus(task.status).text }}</StatusBadge>
              </button>
            </li>
          </ul>
          <EmptyState v-else title="暂无推送记录" description="把已发布的课程指派给员工，执行进度会显示在这里。" />
        </SurfacePanel>
      </div>
    </template>
  </div>
</template>
