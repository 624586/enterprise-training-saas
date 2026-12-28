<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { RefreshCw } from 'lucide-vue-next'
import { getCompletionReport, getEmployeeProgress, getExamReport } from '../api/data'
import { getDepartmentTree } from '../api/user'
import type { CompletionReport, Department, EmployeeProgress, ExamStatistics } from '../api/types'
import PageHeader from '../components/ui/PageHeader.vue'
import SurfacePanel from '../components/ui/SurfacePanel.vue'
import EmptyState from '../components/ui/EmptyState.vue'

const loading = ref(false)
const recentDays = ref(30)
const departmentId = ref('')
const departments = ref<Department[]>([])
const completion = ref<CompletionReport | null>(null)
const exam = ref<ExamStatistics | null>(null)
const employees = ref<EmployeeProgress[]>([])
const employeeTotal = ref(0)
const pageNo = ref(1)
const pageSize = 20
const employeeLoading = ref(false)

const departmentOptions = computed(() => {
  const result: Array<{ id: string; name: string }> = []
  const visit = (items: Department[], prefix = '') => {
    for (const item of items) {
      const name = prefix ? `${prefix} / ${item.name}` : item.name
      result.push({ id: String(item.id), name })
      if (item.children?.length) visit(item.children, name)
    }
  }
  visit(departments.value)
  return result
})

const summary = computed(() => completion.value || {
  totalAssignments: 0,
  completedAssignments: 0,
  inProgressAssignments: 0,
  overdueAssignments: 0,
  completionRate: 0,
  byCourse: [],
  byDepartment: [],
})

const scoreMax = computed(() => Math.max(1, ...(exam.value?.scoreDistribution || []).map((item) => item.count || 0)))
const sortedDepartmentRows = computed(() => [...(completion.value?.byDepartment || [])].sort((a, b) => b.completionRate - a.completionRate))
const hardestQuestions = computed(() => (exam.value?.questionAccuracy || []).slice(0, 5))

function rate(value?: number) {
  return `${Number(value || 0).toFixed(1)}%`
}

function progressWidth(value?: number) {
  return `${Math.max(0, Math.min(100, Number(value || 0)))}%`
}

function formatTime(value?: string) {
  return value ? value.replace('T', ' ') : '—'
}

async function loadSummary() {
  const [completionResult, examResult] = await Promise.allSettled([
    getCompletionReport(recentDays.value),
    getExamReport(),
  ])
  completion.value = completionResult.status === 'fulfilled' ? completionResult.value : null
  exam.value = examResult.status === 'fulfilled' ? examResult.value : null
}

async function loadEmployees() {
  employeeLoading.value = true
  try {
    const result = await getEmployeeProgress({
      pageNo: pageNo.value,
      pageSize,
      departmentId: departmentId.value || undefined,
    })
    employees.value = result.list || []
    employeeTotal.value = result.total || 0
  } catch {
    employees.value = []
    employeeTotal.value = 0
  } finally {
    employeeLoading.value = false
  }
}

async function load() {
  loading.value = true
  const departmentResult = await Promise.allSettled([getDepartmentTree()])
  departments.value = departmentResult[0].status === 'fulfilled' ? departmentResult[0].value : []
  await Promise.all([loadSummary(), loadEmployees()])
  loading.value = false
}

watch(recentDays, loadSummary)
watch(departmentId, () => {
  if (pageNo.value !== 1) {
    pageNo.value = 1
    return
  }
  loadEmployees()
})
watch(pageNo, loadEmployees)
onMounted(load)
</script>

<template>
  <div class="flex flex-col gap-8" v-loading="loading">
    <PageHeader title="学习报表" description="查看课程完成情况、考试结果和员工近期学习进度。">
      <template #actions>
        <el-select v-model="recentDays" class="!w-36" aria-label="统计周期">
          <el-option :value="7" label="近 7 天" />
          <el-option :value="30" label="近 30 天" />
          <el-option :value="90" label="近 90 天" />
        </el-select>
        <el-button :icon="RefreshCw" :loading="loading || employeeLoading" @click="load">刷新</el-button>
      </template>
    </PageHeader>

    <section v-if="completion" aria-label="学习关键数据" class="grid grid-cols-2 gap-x-8 gap-y-6 border-y border-divider py-5 sm:grid-cols-3 xl:grid-cols-5">
      <div>
        <p class="text-[13px] text-ink-2">学习任务</p>
        <p class="mt-1.5 text-2xl font-semibold tabular-nums text-ink">{{ summary.totalAssignments }}</p>
      </div>
      <div>
        <p class="text-[13px] text-ink-2">已完成</p>
        <p class="mt-1.5 text-2xl font-semibold tabular-nums text-ink">{{ summary.completedAssignments }}</p>
      </div>
      <div>
        <p class="text-[13px] text-ink-2">学习中</p>
        <p class="mt-1.5 text-2xl font-semibold tabular-nums text-ink">{{ summary.inProgressAssignments }}</p>
      </div>
      <div>
        <p class="text-[13px] text-ink-2">逾期任务</p>
        <p class="mt-1.5 text-2xl font-semibold tabular-nums text-ink">{{ summary.overdueAssignments }}</p>
      </div>
      <div>
        <p class="text-[13px] text-ink-2">完课率</p>
        <p class="mt-1.5 text-2xl font-semibold tabular-nums text-accent">{{ rate(summary.completionRate) }}</p>
      </div>
    </section>

    <div class="grid items-start gap-6 xl:grid-cols-2">
      <SurfacePanel title="课程完成情况" :description="`按近 ${recentDays} 天的学习统计`">
        <div v-if="completion?.byCourse.length" class="overflow-x-auto">
          <table class="w-full min-w-[560px] text-sm">
            <thead class="text-left text-xs font-normal text-ink-2">
              <tr class="h-9 border-b border-divider"><th class="font-normal">课程</th><th class="w-28 text-right font-normal">完成 / 指派</th><th class="w-28 text-right font-normal">完课率</th></tr>
            </thead>
            <tbody>
              <tr v-for="course in completion.byCourse" :key="course.courseId" class="h-12 border-b border-divider last:border-0">
                <td class="max-w-[270px] truncate pr-4 font-medium text-ink" :title="course.courseName">{{ course.courseName }}</td>
                <td class="text-right tabular-nums text-ink-2">{{ course.completedCount }} / {{ course.assignedCount }}</td>
                <td class="text-right font-medium tabular-nums text-ink">{{ rate(course.completionRate) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <EmptyState v-else title="暂无课程完成数据" description="员工开始学习并提交进度后，统计会显示在这里。" />
      </SurfacePanel>

      <SurfacePanel title="部门完成情况" :description="`活跃成员统计范围：近 ${recentDays} 天`">
        <div v-if="sortedDepartmentRows.length" class="space-y-4">
          <div v-for="department in sortedDepartmentRows" :key="department.departmentId || department.departmentName" class="min-w-0">
            <div class="flex items-baseline justify-between gap-4">
              <span class="min-w-0 truncate text-sm font-medium text-ink">{{ department.departmentName }}</span>
              <span class="shrink-0 text-sm tabular-nums text-ink">{{ rate(department.completionRate) }}</span>
            </div>
            <div class="mt-2 h-1.5 overflow-hidden rounded-full bg-divider" role="img" :aria-label="`${department.departmentName}完课率${rate(department.completionRate)}`">
              <div class="h-full rounded-full bg-accent" :style="{ width: progressWidth(department.completionRate) }" />
            </div>
            <p class="mt-1.5 text-xs text-ink-2">已完成 {{ department.completedCount }} / {{ department.assignedCount }} 项 · 活跃 {{ department.activeMembers }} / {{ department.totalMembers }} 人</p>
          </div>
        </div>
        <EmptyState v-else title="暂无部门统计" description="为员工分配部门并开始培训后，这里会显示部门进度。" />
      </SurfacePanel>
    </div>

    <div class="grid items-start gap-6 xl:grid-cols-[1.05fr_0.95fr]">
      <SurfacePanel title="考试分析" description="当前企业全部考试记录">
        <template v-if="exam">
          <div class="grid grid-cols-2 gap-6 border-b border-divider pb-5 sm:grid-cols-4">
            <div><p class="text-xs text-ink-2">考试记录</p><p class="mt-1 text-xl font-semibold tabular-nums text-ink">{{ exam.totalRecords }}</p></div>
            <div><p class="text-xs text-ink-2">参与人数</p><p class="mt-1 text-xl font-semibold tabular-nums text-ink">{{ exam.participantCount }}</p></div>
            <div><p class="text-xs text-ink-2">通过率</p><p class="mt-1 text-xl font-semibold tabular-nums text-ink">{{ rate(exam.passRate) }}</p></div>
            <div><p class="text-xs text-ink-2">平均分</p><p class="mt-1 text-xl font-semibold tabular-nums text-ink">{{ Number(exam.averageScore || 0).toFixed(1) }}</p></div>
          </div>
          <div class="pt-5">
            <div class="mb-4 flex items-center justify-between gap-4">
              <h3 class="text-sm font-medium text-ink">分数分布</h3>
              <span class="text-xs text-ink-2">整体正确率 {{ rate(exam.correctRate) }}</span>
            </div>
            <div v-if="exam.scoreDistribution?.length" class="space-y-3">
              <div v-for="item in exam.scoreDistribution" :key="item.bucket" class="grid grid-cols-[52px_1fr_42px] items-center gap-3 text-xs">
                <span class="text-ink-2">{{ item.bucket }}</span>
                <div class="h-2 overflow-hidden rounded-full bg-divider"><div class="h-full rounded-full bg-accent" :style="{ width: `${Math.min(100, (item.count / scoreMax) * 100)}%` }" /></div>
                <span class="text-right tabular-nums text-ink">{{ item.count }}</span>
              </div>
            </div>
            <p v-else class="text-sm text-ink-2">还没有考试记录。</p>
          </div>
          <div v-if="hardestQuestions.length" class="mt-6 border-t border-divider pt-5">
            <h3 class="mb-4 text-sm font-medium text-ink">答对率较低的题目</h3>
            <div class="space-y-3">
              <div v-for="item in hardestQuestions" :key="item.questionId" class="grid grid-cols-[minmax(0,1fr)_112px_44px] items-center gap-3 text-xs">
                <span class="truncate text-ink-2" :title="item.questionName || String(item.questionId)">{{ item.questionName || `题目 ${item.questionId}` }}</span>
                <div class="h-1.5 overflow-hidden rounded-full bg-divider"><div class="h-full rounded-full bg-accent" :style="{ width: progressWidth(item.accuracy) }" /></div>
                <span class="text-right tabular-nums text-ink">{{ rate(item.accuracy) }}</span>
              </div>
            </div>
          </div>
        </template>
        <EmptyState v-else title="考试统计暂不可用" description="请稍后刷新，或确认考试服务已启动。" />
      </SurfacePanel>

      <SurfacePanel title="员工学习进度" description="按近 7 天完课率从低到高排列，优先显示需要跟进的员工">
        <template #actions>
          <el-select v-model="departmentId" clearable placeholder="全部部门" class="!w-40" aria-label="按部门筛选">
            <el-option v-for="department in departmentOptions" :key="department.id" :label="department.name" :value="department.id" />
          </el-select>
        </template>
        <div v-loading="employeeLoading" class="overflow-x-auto">
          <el-table :data="employees" empty-text="暂无员工进度" table-layout="auto" class="min-w-[620px]">
            <el-table-column prop="name" label="员工" min-width="110" show-overflow-tooltip />
            <el-table-column prop="departmentName" label="部门" min-width="100" show-overflow-tooltip>
              <template #default="{ row }">{{ row.departmentName || '未分配' }}</template>
            </el-table-column>
            <el-table-column label="已完成" width="90" align="right">
              <template #default="{ row }"><span class="tabular-nums">{{ row.completedCount }} / {{ row.assignedCount }}</span></template>
            </el-table-column>
            <el-table-column label="完课率" width="90" align="right">
              <template #default="{ row }"><span class="tabular-nums">{{ rate(row.completionRate) }}</span></template>
            </el-table-column>
            <el-table-column label="最近学习" min-width="150" align="right">
              <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ formatTime(row.lastLearnTime) }}</span></template>
            </el-table-column>
          </el-table>
        </div>
        <div v-if="employeeTotal" class="mt-4 flex flex-wrap items-center justify-between gap-3 text-xs text-ink-2">
          <span>共 {{ employeeTotal }} 人</span>
          <el-pagination
            v-model:current-page="pageNo"
            :page-size="pageSize"
            :total="employeeTotal"
            layout="prev, pager, next"
            background
            hide-on-single-page
          />
        </div>
      </SurfacePanel>
    </div>
  </div>
</template>
