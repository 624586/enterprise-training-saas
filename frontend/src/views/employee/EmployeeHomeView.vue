<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight } from 'lucide-vue-next'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import StatusBadge from '../../components/ui/StatusBadge.vue'
import EmptyState from '../../components/ui/EmptyState.vue'
import { getMyLessons } from '../../api/learning'
import type { Lesson } from '../../api/types'
import { useAuthStore } from '../../stores/auth'
import { useTenantStore } from '../../stores/tenant'
import { useLearningStore } from '../../stores/learning'

/** 课表状态：0 待开始、1 学习中、2 已完成、3 已过期。 */
const STATUS_NOT_STARTED = 0
const STATUS_IN_PROGRESS = 1
const STATUS_COMPLETED = 2
const STATUS_EXPIRED = 3

const router = useRouter()
const authStore = useAuthStore()
const tenantStore = useTenantStore()
const learningStore = useLearningStore()
const loading = ref(false)
const lessons = ref<Lesson[]>([])

const completed = computed(() => lessons.value.filter((item) => item.status === STATUS_COMPLETED).length)
const learning = computed(() => lessons.value.filter((item) => item.status === STATUS_IN_PROGRESS).length)
const todo = computed(() => lessons.value.filter((item) => item.status === STATUS_NOT_STARTED).length)
/** “继续学习”卡片展示的第一门未完成课程。 */
const nextLesson = computed(() => lessons.value.find((item) => item.status !== STATUS_COMPLETED))

/** 课表状态文字。 */
function statusText(status: number) {
  if (status === STATUS_IN_PROGRESS) {
    return '学习中'
  }
  if (status === STATUS_COMPLETED) {
    return '已完成'
  }
  if (status === STATUS_EXPIRED) {
    return '已过期'
  }
  return '待开始'
}

/** 课表状态到徽标语义色的映射。 */
function statusTone(status: number): 'positive' | 'caution' | 'danger' | 'neutral' {
  if (status === STATUS_COMPLETED) return 'positive'
  if (status === STATUS_EXPIRED) return 'danger'
  if (status === STATUS_IN_PROGRESS) return 'caution'
  return 'neutral'
}

/** 加载首页数据；没有当前企业时不发请求。 */
async function load() {
  if (!tenantStore.activeTenantId) {
    return
  }
  loading.value = true
  try {
    lessons.value = await getMyLessons()
  } finally {
    loading.value = false
  }
}

onMounted(load)
watch(() => tenantStore.activeTenantId, load)
watch(() => learningStore.version, load)
</script>


<template>
  <div class="flex flex-col gap-10" v-loading="loading">
    <PageHeader :title="`你好，${authStore.userName || '同学'}`" :description="`${tenantStore.currentTenant?.name || ''} 的学习空间`">
      <template #actions>
        <el-button @click="router.push('/learn/courses')">全部课程</el-button>
      </template>
    </PageHeader>

    <section v-if="nextLesson" class="flex flex-col gap-5 rounded-[18px] bg-accent-soft p-7 sm:flex-row sm:items-end sm:justify-between">
      <div class="min-w-0">
        <p class="text-[13px] font-medium text-accent">继续学习</p>
        <h2 class="mt-1.5 truncate text-[24px] font-semibold tracking-[-0.02em] text-ink">{{ nextLesson.courseName }}</h2>
        <p class="mt-2 text-sm text-ink-2">
          {{ nextLesson.status === 0 ? '尚未开始' : `已学习 ${nextLesson.learnedSections} 个小节` }}
          <span class="mx-1.5 text-ink-3">·</span>
          截止 {{ nextLesson.deadline || '未设置' }}
        </p>
      </div>
      <el-button type="primary" class="shrink-0" @click="router.push(nextLesson ? `/learn/courses/${nextLesson.id}` : '/learn/courses')">
        打开课程
        <ArrowRight :size="16" :stroke-width="2" class="ml-1" />
      </el-button>
    </section>

    <section aria-label="学习概况" class="grid grid-cols-2 gap-x-10 gap-y-8 lg:grid-cols-3">
      <div>
        <p class="text-[13px] text-ink-2">课程任务</p>
        <p class="mt-2 text-[36px] font-semibold leading-none tracking-[-0.02em] tabular-nums text-ink">{{ lessons.length }}</p>
        <p class="mt-2 text-[13px] text-ink-3">企业指派的课程</p>
      </div>
      <div>
        <p class="text-[13px] text-ink-2">学习中</p>
        <p class="mt-2 text-[36px] font-semibold leading-none tracking-[-0.02em] tabular-nums text-ink">{{ learning }}</p>
        <p class="mt-2 text-[13px] text-ink-3">{{ todo }} 个尚未开始</p>
      </div>
      <div>
        <p class="text-[13px] text-ink-2">已完成</p>
        <p class="mt-2 text-[36px] font-semibold leading-none tracking-[-0.02em] tabular-nums text-ink">{{ completed }}</p>
        <p class="mt-2 text-[13px] text-ink-3">完成的学习任务</p>
      </div>
    </section>

    <SurfacePanel title="最近学习任务">
      <template #actions>
        <el-button text type="primary" @click="router.push('/learn/courses')">全部</el-button>
      </template>
      <ul v-if="lessons.length" class="divide-y divide-divider">
        <li v-for="lesson in lessons.slice(0, 4)" :key="lesson.id" class="flex items-center gap-4 py-4">
          <span class="grid size-9 shrink-0 place-items-center rounded-[10px] bg-canvas text-sm font-semibold text-ink-2">
            {{ lesson.courseName?.slice(0, 1) }}
          </span>
          <div class="min-w-0 flex-1">
            <p class="truncate text-[14px] font-medium text-ink">{{ lesson.courseName }}</p>
            <p class="text-xs text-ink-3">已学 {{ lesson.learnedSections }} 个小节</p>
          </div>
          <StatusBadge :tone="statusTone(lesson.status)">{{ statusText(lesson.status) }}</StatusBadge>
        </li>
      </ul>
      <EmptyState v-else title="暂无学习任务" description="企业推送课程后，会显示在这里。" />
    </SurfacePanel>
  </div>
</template>
