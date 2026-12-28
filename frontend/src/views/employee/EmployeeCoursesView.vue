<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { getMyLessons } from '../../api/learning'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import StatusBadge from '../../components/ui/StatusBadge.vue'
import EmptyState from '../../components/ui/EmptyState.vue'
import type { Lesson } from '../../api/types'
import { useTenantStore } from '../../stores/tenant'
import { useLearningStore } from '../../stores/learning'

/** 筛选值 -1 表示全部。 */
const FILTER_ALL = -1

const router = useRouter()
const learningStore = useLearningStore()
const tenantStore = useTenantStore()
const loading = ref(false)
const lessons = ref<Lesson[]>([])
const filter = ref(FILTER_ALL)

/** 按当前筛选标签过滤课表。 */
const filtered = computed(() => {
  if (filter.value === FILTER_ALL) {
    return lessons.value
  }
  return lessons.value.filter((item) => item.status === filter.value)
})

const tabs = [
  { value: FILTER_ALL, label: '全部' },
  { value: 0, label: '待开始' },
  { value: 1, label: '学习中' },
  { value: 2, label: '已完成' },
  { value: 3, label: '已过期' },
]

/** 课表状态文字。 */
function statusText(status: number) {
  if (status === 1) {
    return '学习中'
  }
  if (status === 2) {
    return '已完成'
  }
  if (status === 3) {
    return '已过期'
  }
  return '待开始'
}

/** 课表状态到徽标语义色的映射。 */
function statusTone(status: number): 'positive' | 'caution' | 'danger' | 'neutral' {
  if (status === 2) return 'positive'
  if (status === 3) return 'danger'
  if (status === 1) return 'caution'
  return 'neutral'
}

/** 加载课表；没有当前企业时不发请求。 */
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
    <PageHeader title="我的课程" description="企业指派的必修与选修课程。" />

    <div class="flex flex-wrap gap-2" role="tablist" aria-label="按状态筛选">
      <button
        v-for="tab in tabs"
        :key="tab.label"
        type="button"
        role="tab"
        :aria-selected="filter === tab.value"
        class="h-8 rounded-full px-4 text-sm transition-colors duration-[160ms]"
        :class="filter === tab.value ? 'bg-ink font-medium text-white' : 'bg-surface text-ink-2 hover:text-ink'"
        @click="filter = tab.value"
      >
        {{ tab.label }}
      </button>
    </div>

    <SurfacePanel>
      <ul v-if="filtered.length" class="divide-y divide-divider">
        <li v-for="lesson in filtered" :key="lesson.id" class="flex cursor-pointer items-center gap-4 rounded-[10px] py-4 transition-colors hover:bg-canvas" @click="router.push(`/learn/courses/${lesson.id}`)">
          <span class="grid size-10 shrink-0 place-items-center rounded-[12px] bg-accent-soft text-sm font-semibold text-accent">
            {{ lesson.courseName?.slice(0, 1) }}
          </span>
          <div class="min-w-0 flex-1">
            <p class="truncate text-[15px] font-medium text-ink">{{ lesson.courseName }}</p>
            <p class="mt-0.5 text-xs text-ink-3">
              已学习 {{ lesson.learnedSections }} 个小节
              <span class="mx-1.5">·</span>
              截止 <span class="tabular-nums">{{ lesson.deadline || '未设置' }}</span>
            </p>
          </div>
          <span class="hidden text-xs text-ink-3 sm:inline">{{ lesson.source === 2 ? '推送指派' : '企业指派' }}</span>
          <StatusBadge :tone="statusTone(lesson.status)">{{ statusText(lesson.status) }}</StatusBadge>
        </li>
      </ul>
      <EmptyState v-else title="没有符合条件的课程" description="切换筛选条件，或等待企业推送新任务。" />
    </SurfacePanel>
  </div>
</template>