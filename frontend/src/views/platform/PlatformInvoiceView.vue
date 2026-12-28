<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { RefreshCw } from 'lucide-vue-next'
import { getPlatformInvoicePage, issuePlatformInvoice, rejectPlatformInvoice } from '../../api/platform'
import type { InvoiceApplication } from '../../api/types'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import StatusBadge from '../../components/ui/StatusBadge.vue'
import EmptyState from '../../components/ui/EmptyState.vue'

const loading = ref(false)
const rows = ref<InvoiceApplication[]>([])
const total = ref(0)
const pageNo = ref(1)
const pageSize = ref(20)
const status = ref<number | undefined>(0)

function statusMeta(value: number): { text: string; tone: 'positive' | 'caution' | 'danger' | 'neutral' } {
  if (value === 1) return { text: '已开具', tone: 'positive' }
  if (value === 2) return { text: '已驳回', tone: 'danger' }
  return { text: '待处理', tone: 'caution' }
}

async function load() {
  loading.value = true
  try {
    const page = await getPlatformInvoicePage({ pageNo: pageNo.value, pageSize: pageSize.value, status: status.value })
    rows.value = page.list
    total.value = page.total
  } finally {
    loading.value = false
  }
}

async function issue(row: InvoiceApplication) {
  const { value: invoiceNumber } = await ElMessageBox.prompt(
    `为「${row.invoiceTitle}」登记发票号码。`,
    '开具发票',
    { inputPlaceholder: '发票号码', inputValidator: (value) => Boolean(value && value.trim()) || '请输入发票号码' },
  )
  const { value: downloadUrl } = await ElMessageBox.prompt(
    '录入企业可访问的发票下载链接。',
    '发票下载链接',
    { inputPlaceholder: 'https://…', inputValidator: (value) => Boolean(value && value.trim()) || '请输入下载链接' },
  )
  await issuePlatformInvoice(String(row.id), String(row.tenantId), {
    invoiceNumber: invoiceNumber.trim(),
    downloadUrl: downloadUrl.trim(),
  })
  ElMessage.success('发票信息已登记')
  await load()
}

async function reject(row: InvoiceApplication) {
  const { value } = await ElMessageBox.prompt(
    `驳回「${row.invoiceTitle}」的发票申请，请填写原因。`,
    '驳回申请',
    { inputPlaceholder: '驳回原因', inputValidator: (text) => Boolean(text && text.trim()) || '请填写驳回原因' },
  )
  await rejectPlatformInvoice(String(row.id), String(row.tenantId), value.trim())
  ElMessage.success('已驳回申请')
  await load()
}

function onPageChange(value: number) {
  pageNo.value = value
  load()
}

onMounted(load)
</script>

<template>
  <div class="flex flex-col gap-10" v-loading="loading">
    <PageHeader title="发票管理" description="核对企业提交的已支付账单申请，手动登记发票号码和下载链接，或填写驳回原因。">
      <template #actions>
        <el-button :icon="RefreshCw" @click="load">刷新</el-button>
      </template>
    </PageHeader>

    <SurfacePanel>
      <div class="mb-6 flex flex-wrap items-center gap-3">
        <el-select v-model="status" class="w-36" clearable placeholder="全部状态" @change="load">
          <el-option label="待处理" :value="0" />
          <el-option label="已开具" :value="1" />
          <el-option label="已驳回" :value="2" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
      </div>

      <el-table v-if="rows.length" :data="rows" empty-text="暂无发票申请">
        <el-table-column label="企业" min-width="170">
          <template #default="{ row }">
            <p class="font-medium text-ink">{{ row.tenantName || '企业' }}</p>
            <p class="text-xs tabular-nums text-ink-3">ID {{ row.tenantId }}</p>
          </template>
        </el-table-column>
        <el-table-column label="账单" min-width="150">
          <template #default="{ row }">
            <p class="text-ink">账单 {{ row.billId }}</p>
            <p class="text-xs tabular-nums text-ink-3">申请人 {{ row.applicantId || '—' }}</p>
          </template>
        </el-table-column>
        <el-table-column label="发票抬头 / 税号" min-width="210">
          <template #default="{ row }">
            <p class="break-all text-ink">{{ row.invoiceTitle }}</p>
            <p class="break-all text-xs text-ink-3">{{ row.taxNumber || '未填写税号' }}</p>
          </template>
        </el-table-column>
        <el-table-column prop="appliedTime" label="申请时间" width="180">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ row.appliedTime || row.createTime || '—' }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <StatusBadge :tone="statusMeta(row.status).tone">{{ statusMeta(row.status).text }}</StatusBadge>
            <p v-if="row.status === 2 && row.rejectReason" class="mt-1 line-clamp-2 text-xs text-ink-3">{{ row.rejectReason }}</p>
          </template>
        </el-table-column>
        <el-table-column label="发票" min-width="180">
          <template #default="{ row }">
            <p v-if="row.invoiceNumber" class="text-sm text-ink">{{ row.invoiceNumber }}</p>
            <el-link v-if="row.downloadUrl" :href="row.downloadUrl" target="_blank" rel="noopener noreferrer" type="primary">下载链接</el-link>
            <span v-if="!row.invoiceNumber && !row.downloadUrl" class="text-xs text-ink-3">—</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <div v-if="row.status === 0" class="flex items-center gap-1">
              <el-button text type="primary" @click="issue(row)">登记发票</el-button>
              <el-button text type="danger" @click="reject(row)">驳回</el-button>
            </div>
            <span v-else class="text-xs text-ink-3">已处理</span>
          </template>
        </el-table-column>
      </el-table>
      <EmptyState v-else title="暂无发票申请" description="企业管理员为已支付账单申请开票后，申请会显示在这里处理。" />

      <el-pagination
        v-if="total > pageSize"
        layout="prev, pager, next, total"
        :total="total"
        :page-size="pageSize"
        :current-page="pageNo"
        class="mt-4"
        @current-change="onPageChange"
      />
    </SurfacePanel>
  </div>
</template>
