<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { Eye } from 'lucide-vue-next'
import { getExamRecordDetail, getMyExamRecords } from '../../api/exam'
import type { ExamRecord, ExamResult } from '../../api/types'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import EmptyState from '../../components/ui/EmptyState.vue'

const records = ref<ExamRecord[]>([])
const total = ref(0)
const pageNo = ref(1)
const pageSize = 10
const loading = ref(false)
const detailLoading = ref(false)
const drawerOpen = ref(false)
const selected = ref<ExamRecord | null>(null)
const results = ref<ExamResult[]>([])

function didPass(record: ExamRecord) {
  return record.totalScore > 0 && record.score * 100 >= record.totalScore * 60
}

function durationLabel(value?: number) {
  const seconds = Math.max(0, Math.floor(Number(value || 0)))
  const minutes = Math.floor(seconds / 60)
  const remainder = seconds % 60
  return minutes ? `${minutes}分${String(remainder).padStart(2, '0')}秒` : `${remainder}秒`
}

function dateLabel(value?: string) {
  return value ? value.replace('T', ' ') : '—'
}

async function load() {
  loading.value = true
  try {
    const result = await getMyExamRecords({ pageNo: pageNo.value, pageSize })
    records.value = result.list || []
    total.value = result.total || 0
  } catch {
    records.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

async function showDetail(record: ExamRecord) {
  selected.value = record
  results.value = []
  drawerOpen.value = true
  detailLoading.value = true
  try {
    results.value = await getExamRecordDetail(String(record.id))
  } catch {
    results.value = []
  } finally {
    detailLoading.value = false
  }
}

watch(pageNo, load)
onMounted(load)
</script>

<template>
  <div class="flex flex-col gap-8">
    <PageHeader title="考试记录" description="查看每次考试的得分、用时和逐题批阅结果。" />
    <SurfacePanel :title="`我的考试`" :description="`共 ${total} 次`">
      <div v-if="records.length" class="overflow-x-auto">
      <el-table v-loading="loading" :data="records" table-layout="auto" class="min-w-[680px]">
        <el-table-column label="考试" min-width="220" show-overflow-tooltip>
          <template #default="{ row }"><span class="font-medium text-ink">{{ row.examName || `考试 ${row.examId}` }}</span></template>
        </el-table-column>
        <el-table-column label="得分" width="120" align="right">
          <template #default="{ row }"><span class="tabular-nums text-ink">{{ row.score }} / {{ row.totalScore }}</span></template>
        </el-table-column>
        <el-table-column label="结果" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="didPass(row) ? 'success' : 'danger'" effect="plain">{{ didPass(row) ? '通过' : '未通过' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="用时" width="110" align="right">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ durationLabel(row.duration) }}</span></template>
        </el-table-column>
        <el-table-column label="提交时间" min-width="170" align="right">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ dateLabel(row.commitTime) }}</span></template>
        </el-table-column>
        <el-table-column label="答卷" width="100" align="right" fixed="right">
          <template #default="{ row }"><el-button text type="primary" :icon="Eye" @click="showDetail(row)">查看</el-button></template>
        </el-table-column>
      </el-table>
      </div>
      <EmptyState v-else-if="!loading" title="还没有考试记录" description="完成课程中的考试后，成绩和答卷会显示在这里。" />
      <div v-if="total" class="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-divider pt-4 text-xs text-ink-2">
        <span>共 {{ total }} 次考试</span>
        <el-pagination v-model:current-page="pageNo" :page-size="pageSize" :total="total" layout="prev, pager, next" background hide-on-single-page />
      </div>
    </SurfacePanel>

    <el-drawer v-model="drawerOpen" :title="selected?.examName || '考试答卷'" size="min(640px, 100vw)" destroy-on-close>
      <div v-loading="detailLoading" class="space-y-4">
        <div v-if="selected" class="flex flex-wrap items-center justify-between gap-3 border-b border-divider pb-4">
          <span class="text-sm font-medium tabular-nums text-ink">得分 {{ selected.score }} / {{ selected.totalScore }}</span>
          <span class="text-xs tabular-nums text-ink-2">{{ dateLabel(selected.commitTime) }} · {{ durationLabel(selected.duration) }}</span>
        </div>
        <EmptyState v-if="!detailLoading && !results.length" title="没有答卷明细" description="对应题目可能已被移除，或服务暂时无法读取。" />
        <article v-for="(item, index) in results" :key="item.questionId" class="border-b border-divider pb-4 last:border-0">
          <div class="flex items-start justify-between gap-3">
            <h3 class="text-sm font-medium leading-6 text-ink">{{ index + 1 }}. {{ item.name }}</h3>
            <span class="shrink-0 text-sm tabular-nums text-ink-2">{{ item.score }} 分</span>
          </div>
          <p class="mt-3 text-sm text-ink-2">你的答案：<span class="text-ink">{{ item.userAnswer || '未作答' }}</span></p>
          <p class="mt-1 text-sm text-ink-2">正确答案：<span class="text-ink">{{ item.correctAnswer || '—' }}</span></p>
          <p v-if="item.analysis" class="mt-3 whitespace-pre-wrap rounded-lg bg-canvas px-3 py-2 text-sm leading-6 text-ink-2">{{ item.analysis }}</p>
        </article>
      </div>
    </el-drawer>
  </div>
</template>
