<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { RefreshCw, Search } from 'lucide-vue-next'
import { approveEnterpriseApplication, getEnterpriseApplicationPage, rejectEnterpriseApplication } from '../../api/platform'
import type { EnterpriseApplication } from '../../api/types'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import StatusBadge from '../../components/ui/StatusBadge.vue'
import EmptyState from '../../components/ui/EmptyState.vue'

const loading = ref(false)
const rows = ref<EnterpriseApplication[]>([])
const total = ref(0)
const pageNo = ref(1)
const pageSize = ref(20)
const keyword = ref('')
/** 审核状态筛选，未选择表示全部。 */
const status = ref<number | undefined>(0)

/** 状态到文案与徽标语义的映射。 */
function statusMeta(value: number): { text: string; tone: 'positive' | 'caution' | 'danger' | 'neutral' } {
  if (value === 1) return { text: '已通过', tone: 'positive' }
  if (value === 2) return { text: '已驳回', tone: 'danger' }
  return { text: '待审核', tone: 'caution' }
}

/** 加载入驻申请分页列表。 */
async function load() {
  loading.value = true
  try {
    const page = await getEnterpriseApplicationPage({
      pageNo: pageNo.value,
      pageSize: pageSize.value,
      status: status.value,
      keyword: keyword.value || undefined,
    })
    rows.value = page.list
    total.value = page.total
  } finally {
    loading.value = false
  }
}

/** 审核通过：服务端会创建企业并把申请人绑定为企业管理员。 */
async function approve(row: EnterpriseApplication) {
  await ElMessageBox.confirm(
    `通过后将为「${row.companyName}」创建企业，并把申请人「${row.applicantName || row.applicantPhone}」绑定为企业管理员。是否继续？`,
    '审核通过',
    { type: 'warning' },
  )
  await approveEnterpriseApplication(String(row.id))
  ElMessage.success('已通过，企业已创建并绑定管理员')
  await load()
}

/** 驳回申请，必须填写原因，申请人可据此补充资料。 */
async function reject(row: EnterpriseApplication) {
  const { value } = await ElMessageBox.prompt(
    `驳回「${row.companyName}」的入驻申请，请填写原因。`,
    '驳回申请',
    { inputPlaceholder: '例如：企业编码重复，请更换后重新提交', inputValidator: (text) => Boolean(text && text.trim()) || '请填写驳回原因' },
  )
  await rejectEnterpriseApplication(String(row.id), value.trim())
  ElMessage.success('已驳回')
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
    <PageHeader title="入驻审核" description="企业管理员注册后需在此审核，通过后才会创建企业并绑定管理员。">
      <template #actions>
        <el-button :icon="RefreshCw" @click="load">刷新</el-button>
      </template>
    </PageHeader>

    <SurfacePanel>
      <div class="mb-6 flex flex-wrap items-center gap-3">
        <el-input v-model="keyword" class="w-72 max-sm:w-full" clearable placeholder="企业名称、编码、联系人" :prefix-icon="Search" @keyup.enter="load" />
        <el-select v-model="status" class="w-36" clearable placeholder="全部状态" @change="load">
          <el-option label="待审核" :value="0" />
          <el-option label="已通过" :value="1" />
          <el-option label="已驳回" :value="2" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
      </div>

      <template v-if="rows.length">
        <div class="hidden 2xl:block">
          <el-table :data="rows" empty-text="暂无入驻申请">
            <el-table-column label="企业" min-width="200">
              <template #default="{ row }">
                <p class="truncate text-[14px] font-medium text-ink">{{ row.companyName }}</p>
                <p class="truncate text-xs text-ink-3">{{ row.companyCode }}</p>
              </template>
            </el-table-column>
            <el-table-column label="申请人" min-width="150">
              <template #default="{ row }">
                <p class="truncate text-[14px] text-ink">{{ row.applicantName || '—' }}</p>
                <p class="truncate text-xs tabular-nums text-ink-3">{{ row.applicantPhone }}</p>
              </template>
            </el-table-column>
            <el-table-column label="联系方式" min-width="150">
              <template #default="{ row }">
                <p class="truncate text-[13px] text-ink-2">{{ row.contactName }}</p>
                <p class="truncate text-xs tabular-nums text-ink-3">{{ row.contactPhone }}</p>
              </template>
            </el-table-column>
            <el-table-column prop="industry" label="行业" width="130">
              <template #default="{ row }"><span class="text-ink-2">{{ row.industry || '—' }}</span></template>
            </el-table-column>
            <el-table-column prop="employeeScale" label="规模" width="120">
              <template #default="{ row }"><span class="text-ink-2">{{ row.employeeScale || '—' }}</span></template>
            </el-table-column>
            <el-table-column prop="createTime" label="提交时间" width="180">
              <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ row.createTime }}</span></template>
            </el-table-column>
            <el-table-column label="状态" width="110">
              <template #default="{ row }">
                <StatusBadge :tone="statusMeta(row.status).tone">{{ statusMeta(row.status).text }}</StatusBadge>
                <p v-if="row.status === 2 && row.rejectReason" class="mt-1 line-clamp-2 text-xs text-ink-3">{{ row.rejectReason }}</p>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="150" fixed="right">
              <template #default="{ row }">
                <div v-if="row.status === 0" class="flex items-center gap-1">
                  <el-button text type="primary" @click="approve(row)">通过</el-button>
                  <el-button text type="danger" @click="reject(row)">驳回</el-button>
                </div>
                <span v-else class="text-xs text-ink-3">已处理</span>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <div class="space-y-3 2xl:hidden">
          <article v-for="row in rows" :key="String(row.id)" class="rounded-xl border border-divider bg-canvas/40 p-4">
            <div class="flex items-start justify-between gap-3">
              <div class="min-w-0">
                <p class="break-words text-sm font-semibold text-ink">{{ row.companyName }}</p>
                <p class="mt-1 break-all text-xs text-ink-3">{{ row.companyCode }}</p>
              </div>
              <div class="shrink-0">
                <StatusBadge :tone="statusMeta(row.status).tone">{{ statusMeta(row.status).text }}</StatusBadge>
              </div>
            </div>

            <dl class="mt-4 grid grid-cols-2 gap-x-4 gap-y-3">
              <div class="min-w-0">
                <dt class="text-xs text-ink-3">申请人</dt>
                <dd class="mt-1 break-words text-sm text-ink">{{ row.applicantName || '—' }}</dd>
                <dd class="mt-0.5 break-all text-xs tabular-nums text-ink-3">{{ row.applicantPhone || '—' }}</dd>
              </div>
              <div class="min-w-0">
                <dt class="text-xs text-ink-3">联系方式</dt>
                <dd class="mt-1 break-words text-sm text-ink">{{ row.contactName || '—' }}</dd>
                <dd class="mt-0.5 break-all text-xs tabular-nums text-ink-3">{{ row.contactPhone || '—' }}</dd>
              </div>
              <div class="min-w-0">
                <dt class="text-xs text-ink-3">行业</dt>
                <dd class="mt-1 break-words text-sm text-ink-2">{{ row.industry || '—' }}</dd>
              </div>
              <div class="min-w-0">
                <dt class="text-xs text-ink-3">规模</dt>
                <dd class="mt-1 break-words text-sm text-ink-2">{{ row.employeeScale || '—' }}</dd>
              </div>
              <div class="col-span-2 min-w-0">
                <dt class="text-xs text-ink-3">提交时间</dt>
                <dd class="mt-1 break-words text-xs tabular-nums text-ink-2">{{ row.createTime || '—' }}</dd>
              </div>
            </dl>

            <p v-if="row.status === 2 && row.rejectReason" class="mt-3 break-words text-xs leading-5 text-ink-3">
              驳回原因：{{ row.rejectReason }}
            </p>

            <div v-if="row.status === 0" class="mt-4 flex gap-2 border-t border-divider pt-3">
              <el-button class="flex-1" type="primary" @click="approve(row)">通过</el-button>
              <el-button class="flex-1" type="danger" @click="reject(row)">驳回</el-button>
            </div>
          </article>
        </div>
      </template>
      <EmptyState v-else title="暂无入驻申请" description="企业管理员提交申请后，会出现在这里等待审核。" />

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
