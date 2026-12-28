<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { RefreshCw, Search, X } from 'lucide-vue-next'
import { getPlatformAuditLogPage } from '../../api/platform'
import type { PlatformAuditLog } from '../../api/types'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import EmptyState from '../../components/ui/EmptyState.vue'

const loading = ref(false)
const rows = ref<PlatformAuditLog[]>([])
const total = ref(0)
const pageNo = ref(1)
const pageSize = ref(20)
const filters = reactive({ tenantId: '', operatorId: '', action: '', resourceId: '' })

const actionLabels: Record<string, string> = {
  'tenant.create_for_user': '为用户开通企业',
  'tenant.status.update': '更新企业状态',
  'tenant.branding.update': '更新企业品牌资料',
  'operator.role.update': '更新平台账号角色',
  'operator.status.update': '更新平台账号状态',
  'application.approve': '通过企业入驻申请',
  'application.reject': '驳回企业入驻申请',
  'exchange_code.batch.create': '批量生成兑换码',
  'invoice.issue': '登记发票信息',
  'invoice.reject': '驳回发票申请',
}

const resourceLabels: Record<string, string> = {
  tenant: '企业',
  user: '用户',
  platform_operator: '平台账号',
  enterprise_application: '入驻申请',
  exchange_code: '兑换码批次',
  invoice_application: '发票申请',
  'us/members': '企业成员',
  'us/departments': '企业部门',
  'as/roles': '企业角色',
  'as/permissions': '企业权限',
  'ts/tenants': '企业资料',
  'ts/subscriptions': '企业订阅',
  'ts/invite-codes': '企业邀请码',
  'cs/courses': '课程',
  'cs/chapters': '课程章节',
  'cs/sections': '课程小节',
  'es/questions': '考试题目',
  'es/exams': '考试',
  'trs/orders': '订单',
  'prs/coupons': '优惠券',
  'prs/exchange-codes': '兑换码',
  'push/tasks': '推送任务',
  'ms/notices': '企业公告',
  'ds/reports': '员工学习报表',
}

async function load() {
  loading.value = true
  try {
    const page = await getPlatformAuditLogPage({
      pageNo: pageNo.value,
      pageSize: pageSize.value,
      tenantId: filters.tenantId.trim() || undefined,
      operatorId: filters.operatorId.trim() || undefined,
      action: filters.action.trim() || undefined,
      resourceId: filters.resourceId.trim() || undefined,
    })
    rows.value = page.list
    total.value = page.total
  } finally {
    loading.value = false
  }
}

function search() {
  pageNo.value = 1
  load()
}

function reset() {
  filters.tenantId = ''
  filters.operatorId = ''
  filters.action = ''
  filters.resourceId = ''
  search()
}

function actionLabel(action: string) {
  if (action.startsWith('data.read.')) return '查看敏感企业数据'
  if (action.startsWith('business.')) return '企业业务变更'
  return actionLabels[action] || action
}

function operatorRoleLabel(role: string) {
  if (role === 'TENANT_USER') return '企业用户'
  if (role === 'PLATFORM_ADMIN') return '平台超级管理员'
  if (role === 'PLATFORM_OPS') return '平台运营'
  return role || '未知角色'
}

function statusMeta(status: number) {
  if (status === 1) return { text: '成功', type: 'success' as const }
  if (status === 2) return { text: '失败', type: 'danger' as const }
  return { text: '处理中', type: 'warning' as const }
}

function onPageChange(value: number) {
  pageNo.value = value
  load()
}

onMounted(load)
</script>

<template>
  <div class="flex flex-col gap-8" v-loading="loading">
    <PageHeader title="操作审计" description="查看平台管理、企业业务变更和敏感员工数据访问的操作人、目标企业、接口与结果。请求正文、查询条件、兑换码、发票链接及驳回原因不会写入日志。">
      <template #actions>
        <el-button :icon="RefreshCw" @click="load">刷新</el-button>
      </template>
    </PageHeader>

    <SurfacePanel>
      <div class="mb-5 grid gap-3 sm:grid-cols-2 xl:grid-cols-[1fr_1fr_1.2fr_1fr_auto_auto]">
        <el-input v-model="filters.tenantId" clearable placeholder="企业 ID" @keyup.enter="search" />
        <el-input v-model="filters.operatorId" clearable placeholder="操作人 ID" @keyup.enter="search" />
        <el-input v-model="filters.action" clearable placeholder="操作类型，如 invoice.issue" @keyup.enter="search" />
        <el-input v-model="filters.resourceId" clearable placeholder="目标 ID" @keyup.enter="search" />
        <el-button type="primary" :icon="Search" @click="search">查询</el-button>
        <el-button :icon="X" @click="reset">清空</el-button>
      </div>

      <el-table v-if="rows.length" :data="rows" row-key="id" empty-text="暂无审计记录">
        <el-table-column prop="createTime" label="时间" width="180" />
        <el-table-column label="操作人" min-width="145">
          <template #default="{ row }">
            <p class="font-medium text-ink">{{ row.operatorId }}</p>
            <p class="text-xs text-ink-3">{{ operatorRoleLabel(row.operatorRole) }}</p>
          </template>
        </el-table-column>
        <el-table-column label="操作" min-width="175">
          <template #default="{ row }">
            <p class="font-medium text-ink">{{ actionLabel(row.action) }}</p>
            <p class="text-xs text-ink-3">{{ row.action }}</p>
          </template>
        </el-table-column>
        <el-table-column label="企业 ID" min-width="145">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ row.tenantId || '平台级' }}</span></template>
        </el-table-column>
        <el-table-column label="操作对象" min-width="160">
          <template #default="{ row }">
            <span class="text-ink-2">{{ resourceLabels[row.resourceType] || row.resourceType }}</span>
            <span class="ml-1 tabular-nums text-xs text-ink-3">{{ row.resourceId || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="结果" width="100">
          <template #default="{ row }">
            <el-tag :type="statusMeta(row.status).type" effect="light" round>{{ statusMeta(row.status).text }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="summary" label="记录" min-width="210" show-overflow-tooltip />
      </el-table>
      <EmptyState v-else title="暂无审计记录" description="平台管理、企业关键业务变更或敏感员工数据访问发生后，记录会显示在这里。" />

      <el-pagination
        v-if="total > pageSize"
        layout="prev, pager, next, total"
        :total="total"
        :page-size="pageSize"
        :current-page="pageNo"
        class="mt-5"
        @current-change="onPageChange"
      />
    </SurfacePanel>
  </div>
</template>
