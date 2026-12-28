<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RefreshCw } from 'lucide-vue-next'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import { getPlatformDashboard } from '../../api/platform'
import type { PlatformDashboard } from '../../api/types'

const loading = ref(false)
const data = ref<PlatformDashboard | null>(null)

/** 金额格式化为人民币显示，缺失时按 0 处理。 */
const money = (value?: number) => `¥${(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2 })}`

/** 顶部四个指标卡。 */
const cards = computed(() => [
  { label: '企业总数', value: data.value?.totalTenants || 0, note: `正常 ${data.value?.activeTenants || 0}` },
  { label: '本月收入', value: money(data.value?.currentMonthRevenue), note: `累计 ${money(data.value?.totalRevenue)}` },
  { label: '30 天内到期', value: data.value?.expiringSoonTenants || 0, note: '需要续费跟进' },
  { label: '试用企业', value: data.value?.trialTenants || 0, note: '当前处于试用期' },
])

/** 企业结构三条进度：正常、试用、欠费或停用，宽度按企业总数换算。 */
const structureRows = computed(() => {
  const total = data.value?.totalTenants || 0
  const width = (value?: number) => (total ? `${((value || 0) / total) * 100}%` : '0%')
  return [
    { label: '正常', value: data.value?.activeTenants || 0, percent: width(data.value?.activeTenants), barClass: 'bg-positive' },
    { label: '试用', value: data.value?.trialTenants || 0, percent: width(data.value?.trialTenants), barClass: 'bg-accent' },
    { label: '欠费/停用', value: data.value?.disabledTenants || 0, percent: width(data.value?.disabledTenants), barClass: 'bg-danger' },
  ]
})

/** 平台资产列表。 */
const assets = computed(() => [
  { label: '平台运营账号', value: data.value?.platformOperatorCount || 0 },
  { label: '到期续费提醒', value: data.value?.expiringSoonTenants || 0 },
])
/** 加载看板数据。 */
async function load() {
  loading.value = true
  try {
    data.value = await getPlatformDashboard()
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>


<template>
  <div class="flex flex-col gap-10" v-loading="loading">
    <PageHeader title="经营看板" description="跨企业查看企业规模、收入、续费风险与平台运营情况。">
      <template #actions>
        <el-button :icon="RefreshCw" @click="load">刷新</el-button>
      </template>
    </PageHeader>

    <section aria-label="平台关键数据" class="grid grid-cols-2 gap-x-10 gap-y-8 lg:grid-cols-4">
      <div v-for="item in cards" :key="item.label">
        <p class="text-[13px] text-ink-2">{{ item.label }}</p>
        <p class="mt-2 text-[32px] font-semibold leading-none tracking-[-0.02em] tabular-nums text-ink">{{ item.value }}</p>
        <p class="mt-2 text-[13px] text-ink-3">{{ item.note }}</p>
      </div>
    </section>

    <div class="grid gap-8 lg:grid-cols-[1.2fr_1fr]">
      <SurfacePanel title="企业结构">
        <ul class="flex flex-col gap-5">
          <li v-for="row in structureRows" :key="row.label" class="grid grid-cols-[64px_1fr_40px] items-center gap-4">
            <span class="text-sm text-ink-2">{{ row.label }}</span>
            <div class="h-1.5 overflow-hidden rounded-full bg-divider">
              <div class="h-full rounded-full transition-[width] duration-[240ms] ease-[cubic-bezier(0.25,0.1,0.25,1)]" :class="row.barClass" :style="{ width: row.percent }" />
            </div>
            <span class="text-right text-sm font-semibold tabular-nums text-ink">{{ row.value }}</span>
          </li>
        </ul>
      </SurfacePanel>

      <SurfacePanel title="平台资产">
        <dl class="divide-y divide-divider">
          <div v-for="item in assets" :key="item.label" class="flex items-baseline justify-between py-3.5">
            <dt class="text-sm text-ink-2">{{ item.label }}</dt>
            <dd class="text-[17px] font-semibold tabular-nums text-ink">{{ item.value }}</dd>
          </div>
        </dl>
      </SurfacePanel>
    </div>
  </div>
</template>
