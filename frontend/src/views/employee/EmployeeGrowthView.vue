<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { Award } from 'lucide-vue-next'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import EmptyState from '../../components/ui/EmptyState.vue'
import { getMyCertificates } from '../../api/exam'
import type { Certificate } from '../../api/types'
import { useTenantStore } from '../../stores/tenant'
import { useLearningStore } from '../../stores/learning'

const tenantStore = useTenantStore()
const learningStore = useLearningStore()
const loading = ref(false)
const certificates = ref<Certificate[]>([])

/** 加载员工证书；没有当前企业时不发请求。 */
async function load() {
  if (!tenantStore.activeTenantId) {
    return
  }
  loading.value = true
  try {
    certificates.value = await getMyCertificates()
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
    <PageHeader title="我的成长" description="通过正式考试后获得的证书会保存在这里。" />

    <SurfacePanel title="我的证书" description="通过正式考试后自动签发">
      <ul v-if="certificates.length" class="grid grid-cols-1 gap-3 md:grid-cols-2">
        <li v-for="item in certificates" :key="item.id" class="flex items-center gap-4 rounded-[14px] bg-canvas p-4">
          <span class="grid size-10 shrink-0 place-items-center rounded-full bg-accent-soft">
            <Award :size="18" :stroke-width="1.8" class="text-accent" />
          </span>
          <div class="min-w-0">
            <p class="truncate text-[14px] font-medium text-ink">{{ item.name }}</p>
            <p class="mt-0.5 text-xs tabular-nums text-ink-3">签发于 {{ item.issueTime || '–' }}</p>
          </div>
        </li>
      </ul>
      <EmptyState v-else title="暂无证书" description="完成课程并通过正式考试后，证书会出现在这里。" />
    </SurfacePanel>
  </div>
</template>
