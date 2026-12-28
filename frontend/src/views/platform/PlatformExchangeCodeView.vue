<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, RefreshCw } from 'lucide-vue-next'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import StatusBadge from '../../components/ui/StatusBadge.vue'
import EmptyState from '../../components/ui/EmptyState.vue'
import { createPlatformExchangeCodes, getPlatformExchangeCodePage } from '../../api/platform'
import type { ExchangeCode } from '../../api/types'

const loading = ref(false)
const saving = ref(false)
const rows = ref<ExchangeCode[]>([])
const total = ref(0)
const pageNo = ref(1)
const pageSize = ref(20)
const status = ref<number | undefined>()
const codeVisible = ref(false)
const generatedCodes = ref<string[]>([])
const form = reactive({ count: 10, targetId: '', expireTime: '' })

async function load() {
  loading.value = true
  try {
    const page = await getPlatformExchangeCodePage({ pageNo: pageNo.value, pageSize: pageSize.value, status: status.value })
    rows.value = page.list
    total.value = page.total
  } finally {
    loading.value = false
  }
}

async function createBatch() {
  if (!form.count) {
    ElMessage.warning('请输入生成数量')
    return
  }
  saving.value = true
  try {
    generatedCodes.value = await createPlatformExchangeCodes({
      count: form.count,
      targetId: form.targetId.trim() || undefined,
      expireTime: form.expireTime || undefined,
    })
    codeVisible.value = true
    ElMessage.success(`已生成 ${generatedCodes.value.length} 个兑换码`)
    await load()
  } finally {
    saving.value = false
  }
}

async function copyCodes() {
  await navigator.clipboard.writeText(generatedCodes.value.join('\n'))
  ElMessage.success('兑换码已复制')
}

async function changeStatus(value: number | undefined) {
  status.value = value
  pageNo.value = 1
  await load()
}

function changePage(value: number) {
  pageNo.value = value
  load()
}

onMounted(load)
</script>

<template>
  <div class="flex flex-col gap-10" v-loading="loading">
    <PageHeader title="兑换码" description="系统管理员批量生成企业可用兑换码，并查看核销情况。">
      <template #actions>
        <el-button :icon="RefreshCw" @click="load">刷新</el-button>
      </template>
    </PageHeader>

    <SurfacePanel title="批量生成兑换码" description="生成后将兑换码提供给企业管理员使用。">
      <div class="grid grid-cols-1 items-end gap-3 rounded-[12px] bg-canvas p-4 md:grid-cols-[140px_1fr_240px_auto]">
        <label class="flex flex-col gap-1.5">
          <span class="text-[13px] text-ink-2">生成数量</span>
          <el-input-number v-model="form.count" :min="1" :max="1000" :controls="false" class="!w-full" />
        </label>
        <label class="flex flex-col gap-1.5">
          <span class="text-[13px] text-ink-2">关联目标（选填）</span>
          <el-input v-model="form.targetId" placeholder="目标 ID" />
        </label>
        <label class="flex flex-col gap-1.5">
          <span class="text-[13px] text-ink-2">过期时间（选填）</span>
          <el-date-picker v-model="form.expireTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="长期有效" class="!w-full" />
        </label>
        <el-button type="primary" :icon="Plus" :loading="saving" class="h-9" @click="createBatch">生成兑换码</el-button>
      </div>
    </SurfacePanel>

    <SurfacePanel title="兑换码记录" description="查看兑换状态、兑换企业和有效期。">
      <template #actions>
        <el-select :model-value="status" clearable placeholder="全部状态" class="w-32" @change="changeStatus">
          <el-option label="未使用" :value="0" />
          <el-option label="已使用" :value="1" />
        </el-select>
      </template>

      <el-table v-if="rows.length" :data="rows" empty-text="暂无兑换码">
        <el-table-column prop="code" label="兑换码" min-width="180">
          <template #default="{ row }"><span class="font-mono text-[13px] tracking-wide text-ink">{{ row.code }}</span></template>
        </el-table-column>
        <el-table-column prop="tenantId" label="发行方" width="150">
          <template #default="{ row }"><span class="text-ink-2">{{ row.tenantId === '0' ? '平台' : `企业 ${row.tenantId}` }}</span></template>
        </el-table-column>
        <el-table-column prop="targetId" label="目标 ID" width="140">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ row.targetId || '—' }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <StatusBadge :tone="row.status === 1 ? 'neutral' : 'positive'">{{ row.status === 1 ? '已使用' : '未使用' }}</StatusBadge>
          </template>
        </el-table-column>
        <el-table-column prop="usedTenantId" label="兑换企业 ID" width="140">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ row.usedTenantId || '—' }}</span></template>
        </el-table-column>
        <el-table-column prop="usedTime" label="兑换时间" width="180">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ row.usedTime || '—' }}</span></template>
        </el-table-column>
        <el-table-column prop="expireTime" label="过期时间" width="180">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ row.expireTime || '长期有效' }}</span></template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="180">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ row.createTime }}</span></template>
        </el-table-column>
      </el-table>
      <EmptyState v-else title="暂无兑换码" description="设置生成数量后创建兑换码，再交给企业管理员兑换。" />

      <el-pagination v-if="total > pageSize" layout="prev, pager, next, total" :total="total" :page-size="pageSize" :current-page="pageNo" class="mt-4" @current-change="changePage" />
    </SurfacePanel>

    <el-dialog v-model="codeVisible" title="兑换码已生成" width="520px">
      <div class="grid max-h-80 grid-cols-2 gap-2 overflow-auto max-sm:grid-cols-1">
        <code v-for="code in generatedCodes" :key="code" class="rounded-[10px] bg-canvas px-3 py-2 font-mono text-[13px] tracking-wide text-ink">{{ code }}</code>
      </div>
      <template #footer>
        <el-button @click="codeVisible = false">关闭</el-button>
        <el-button type="primary" @click="copyCodes">复制全部</el-button>
      </template>
    </el-dialog>
  </div>
</template>
