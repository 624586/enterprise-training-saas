<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { RefreshCw, Search } from 'lucide-vue-next'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import StatusBadge from '../../components/ui/StatusBadge.vue'
import EmptyState from '../../components/ui/EmptyState.vue'
import { getPlatformOperatorPage, updatePlatformRole, updatePlatformUserStatus } from '../../api/platform'
import type { PlatformRole, PlatformUser } from '../../api/types'

const loading = ref(false)
const rows = ref<PlatformUser[]>([])
const total = ref(0)
const pageNo = ref(1)
const pageSize = ref(20)
const keyword = ref('')

/** 加载平台账号分页列表。 */
async function load() {
  loading.value = true
  try {
    const page = await getPlatformOperatorPage({ pageNo: pageNo.value, pageSize: pageSize.value, keyword: keyword.value || undefined })
    rows.value = page.list
    total.value = page.total
  } finally {
    loading.value = false
  }
}

/**
 * 修改平台角色。角色未变化时不处理；变更前需要确认，
 * 因为目标账号的现有登录会因此失效。
 */
async function changeRole(row: PlatformUser, role: PlatformRole) {
  if (role === row.platformRole) {
    return
  }
  await ElMessageBox.confirm(`将「${row.name}」平台角色调整为 ${role}？目标账号现有登录会失效。`, '平台角色变更', { type: 'warning' })
  await updatePlatformRole(String(row.id), role)
  ElMessage.success('平台角色已更新')
  await load()
}

/** 启用或禁用账号。禁用是全局操作，需二次确认，并提示已有登录会失效。 */
async function changeStatus(row: PlatformUser) {
  const nextStatus = row.status === 1 ? 0 : 1
  const action = nextStatus === 0 ? '禁用' : '启用'
  await ElMessageBox.confirm(`确定${action}「${row.name}」？禁用后该账号在所有企业内都无法登录。`, `${action}账号`, { type: 'warning' })
  await updatePlatformUserStatus(String(row.id), nextStatus)
  ElMessage.success(`账号已${action}`)
  await load()
}

onMounted(load)
</script>


<template>
  <div class="flex flex-col gap-10" v-loading="loading">
    <PageHeader title="平台账号" description="平台超级管理员可授予运营角色。角色或状态变更后，目标账号的已有登录会立即失效。">
      <template #actions>
        <el-button :icon="RefreshCw" @click="load">刷新</el-button>
      </template>
    </PageHeader>

    <SurfacePanel>
      <div class="mb-6 flex flex-wrap items-center gap-3">
        <el-input v-model="keyword" class="w-72 max-sm:w-full" clearable placeholder="姓名或手机号" :prefix-icon="Search" @keyup.enter="load" />
        <el-button type="primary" @click="load">查询</el-button>
      </div>

      <el-table v-if="rows.length" :data="rows" empty-text="暂无账号">
        <el-table-column prop="name" label="姓名" min-width="150">
          <template #default="{ row }"><span class="text-[14px] font-medium text-ink">{{ row.name }}</span></template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="150">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ row.phone }}</span></template>
        </el-table-column>
        <el-table-column label="账号状态" width="110">
          <template #default="{ row }">
            <StatusBadge :tone="row.status === 1 ? 'positive' : 'neutral'">{{ row.status === 1 ? '正常' : '禁用' }}</StatusBadge>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="注册时间" width="180">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ row.createTime }}</span></template>
        </el-table-column>
        <el-table-column label="平台角色" width="200">
          <template #default="{ row }">
            <el-select :model-value="row.platformRole" class="w-full" @change="(value: PlatformRole) => changeRole(row, value)">
              <el-option label="普通用户" value="NONE" />
              <el-option label="平台运营" value="PLATFORM_OPS" />
              <el-option label="平台超管" value="PLATFORM_ADMIN" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button text :type="row.status === 1 ? 'danger' : 'primary'" @click="changeStatus(row)">{{ row.status === 1 ? '禁用' : '启用' }}</el-button>
          </template>
        </el-table-column>
      </el-table>
      <EmptyState v-else title="暂无账号" description="调整关键字后再试。" />

      <el-pagination v-if="total > pageSize" layout="prev, pager, next, total" :total="total" :page-size="pageSize" :current-page="pageNo" class="mt-4" @current-change="(value: number) => { pageNo = value; load() }" />
    </SurfacePanel>
  </div>
</template>