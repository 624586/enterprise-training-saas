<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Pencil, RefreshCw, Search } from 'lucide-vue-next'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import StatusBadge from '../../components/ui/StatusBadge.vue'
import EmptyState from '../../components/ui/EmptyState.vue'
import { getPlatformTenantPage, getPlatformTenantPoints, updatePlatformTenantBranding, updatePlatformTenantStatus } from '../../api/platform'import { resolveMediaUrl } from '../../api/media'
import type { Tenant, TenantPointsSummary } from '../../api/types'
import { useAuthStore } from '../../stores/auth'

/** 企业状态：1 正常、0 试用、2 欠费、3 停用。 */
const STATUS_NORMAL = 1
const STATUS_TRIAL = 0
const STATUS_OVERDUE = 2

const authStore = useAuthStore()
const loading = ref(false)
const rows = ref<Tenant[]>([])const pointsByTenant = ref<Record<string, number>>({})const pointsLoadFailed = ref(false)
const total = ref(0)
const pageNo = ref(1)
const pageSize = ref(20)
const keyword = ref('')
const status = ref<number | undefined>()const brandingVisible = ref(false)const brandingSaving = ref(false)const brandingTenant = ref<Tenant | null>(null)const brandingForm = reactive({ name: '', logo: '' })

/** 加载企业分页列表，按当前关键字与状态筛选。 */
async function load() {
  loading.value = true
  try {
    const page = await getPlatformTenantPage({
      pageNo: pageNo.value,
      pageSize: pageSize.value,
      keyword: keyword.value || undefined,
      status: status.value,
    })
    rows.value = page.list
    total.value = page.total    pointsByTenant.value = {}    pointsLoadFailed.value = false    if (authStore.isPlatformAdmin && page.list.length) {      try {        const totals = await getPlatformTenantPoints(page.list.map((tenant) => String(tenant.id)))        pointsByTenant.value = totals.reduce<Record<string, number>>((result, item: TenantPointsSummary) => {          result[String(item.tenantId)] = Number(item.totalPoints || 0)          return result        }, {})      } catch {        pointsLoadFailed.value = true      }    }
  } finally {
    loading.value = false
  }
}

/** 把企业状态码转换为标签文字与颜色；未知状态视为停用。 */
function statusMeta(value: number) {
  if (value === STATUS_NORMAL) {
    return { text: '正常', tone: 'positive' as const }
  }
  if (value === STATUS_TRIAL) {
    return { text: '试用', tone: 'caution' as const }
  }
  if (value === STATUS_OVERDUE) {
    return { text: '欠费', tone: 'danger' as const }
  }
  return { text: '停用', tone: 'neutral' as const }
}

/** 启用或停用企业：正常状态的企业切换为停用，其余切换为正常，操作前需要确认。 */
async function toggle(row: Tenant) {
  const next = row.status === STATUS_NORMAL ? 3 : STATUS_NORMAL
  await ElMessageBox.confirm(`确认${next === STATUS_NORMAL ? '启用' : '停用'}「${row.name}」？`, '企业状态', { type: 'warning' })
  await updatePlatformTenantStatus(String(row.id), next)
  ElMessage.success('企业状态已更新')
  await load()
}/** 打开企业品牌编辑表单。 */function editBranding(row: Tenant) {  brandingTenant.value = row  brandingForm.name = row.name  brandingForm.logo = row.logo || ''  brandingVisible.value = true}/** 保存展示名称与 Logo；企业其他运营资料不会被改动。 */async function saveBranding() {  const tenant = brandingTenant.value  const name = brandingForm.name.trim()  if (!tenant || !name) {    ElMessage.warning('企业展示名称不能为空')    return  }  brandingSaving.value = true  try {    await updatePlatformTenantBranding(String(tenant.id), {      name,      logo: brandingForm.logo.trim() || undefined,    })    await authStore.refreshContext()    brandingVisible.value = false    ElMessage.success('企业品牌资料已更新')    await load()  } finally {    brandingSaving.value = false  }}

onMounted(load)
</script>


<template>
  <div class="flex flex-col gap-10" v-loading="loading">
    <PageHeader title="企业运营" description="管理企业展示名称、Logo 与运营状态。">      <template #actions>
        <el-button :icon="RefreshCw" @click="load">刷新</el-button>
      </template>
    </PageHeader>

    <SurfacePanel>
      <div class="mb-6 flex flex-wrap items-center gap-3">
        <el-input v-model="keyword" class="w-72 max-sm:w-full" clearable placeholder="企业名称、编码、电话" :prefix-icon="Search" @keyup.enter="load" />
        <el-select v-model="status" class="w-36" clearable placeholder="全部状态" @change="load">
          <el-option label="试用" :value="0" />
          <el-option label="正常" :value="1" />
          <el-option label="欠费" :value="2" />
          <el-option label="停用" :value="3" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
      </div>

      <el-table v-if="rows.length" :data="rows" empty-text="暂无企业">
        <el-table-column prop="name" label="企业" min-width="180">
          <template #default="{ row }">            <div class="flex min-w-0 items-center gap-3">              <img v-if="row.logo" :src="resolveMediaUrl(row.logo)" :alt="`${row.name} Logo`" class="size-9 shrink-0 rounded-[10px] bg-canvas object-contain p-1" />              <span v-else class="grid size-9 shrink-0 place-items-center rounded-[10px] bg-accent-soft text-sm font-semibold text-accent">{{ row.name.slice(0, 1) }}</span>              <span class="truncate text-[14px] font-medium text-ink">{{ row.name }}</span>            </div>          </template>        </el-table-column>
        <el-table-column prop="code" label="编码" width="170">
          <template #default="{ row }"><span class="font-mono text-[13px] text-ink-2">{{ row.code }}</span></template>
        </el-table-column>
        <el-table-column v-if="authStore.isPlatformAdmin" label="企业积分" width="120" align="right">          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ pointsLoadFailed ? '—' : pointsByTenant[String(row.id)] ?? 0 }}</span></template>        </el-table-column>        <el-table-column label="状态" width="100">
          <template #default="{ row }"><StatusBadge :tone="statusMeta(row.status).tone">{{ statusMeta(row.status).text }}</StatusBadge></template>
        </el-table-column>
        <el-table-column prop="expireTime" label="到期时间" width="180">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ row.expireTime || '长期有效' }}</span></template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="180">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ row.createTime }}</span></template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right">          <template #default="{ row }">
            <el-button v-if="authStore.isPlatformAdmin" text type="primary" :icon="Pencil" @click="editBranding(row)">品牌</el-button>            <el-button v-if="authStore.isPlatformAdmin" text type="primary" @click="toggle(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
            <span v-else class="text-xs text-ink-3">只读</span>
          </template>
        </el-table-column>
      </el-table>
      <EmptyState v-else title="暂无企业" description="调整关键字或状态筛选后再试。" />

      <el-pagination v-if="total > pageSize" layout="prev, pager, next, total" :total="total" :page-size="pageSize" :current-page="pageNo" class="mt-4" @current-change="(value: number) => { pageNo = value; load() }" />
    </SurfacePanel>
    <el-dialog v-model="brandingVisible" title="企业品牌资料" width="520px" destroy-on-close>      <p class="mb-5 text-sm leading-relaxed text-ink-2">设置后，企业成员切换到该企业时会看到新的企业名称与 Logo。</p>      <el-form label-position="top">        <el-form-item label="企业展示名称" required>          <el-input v-model="brandingForm.name" maxlength="100" show-word-limit placeholder="输入企业名称" />        </el-form-item>        <el-form-item label="Logo 地址">          <el-input v-model="brandingForm.logo" maxlength="255" clearable placeholder="https://... 或 /mds/files/..." />        </el-form-item>      </el-form>      <div class="flex items-center gap-3 rounded-[12px] bg-canvas p-3">        <img v-if="brandingForm.logo.trim()" :src="resolveMediaUrl(brandingForm.logo.trim())" alt="Logo 预览" class="size-10 rounded-[10px] bg-surface object-contain p-1" />        <span v-else class="grid size-10 place-items-center rounded-[10px] bg-accent-soft text-sm font-semibold text-accent">{{ brandingForm.name.trim().slice(0, 1) || '企' }}</span>        <div class="min-w-0">          <p class="truncate text-sm font-semibold text-ink">{{ brandingForm.name || '企业名称预览' }}</p>          <p class="text-xs text-ink-3">企业空间标识</p>        </div>      </div>      <template #footer>        <el-button @click="brandingVisible = false">取消</el-button>        <el-button type="primary" :loading="brandingSaving" @click="saveBranding">保存</el-button>      </template>    </el-dialog>  </div>
</template>