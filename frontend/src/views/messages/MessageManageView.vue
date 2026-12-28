<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { BellRing, Megaphone, Plus, Send } from 'lucide-vue-next'
import { ElMessage } from 'element-plus'
import { createNotice, getNoticePage, sendReminder } from '../../api/messages'
import { getDepartmentTree, getMemberOptions } from '../../api/user'
import type { Department, MemberOption, Notice } from '../../api/types'
import { useTenantStore } from '../../stores/tenant'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import EmptyState from '../../components/ui/EmptyState.vue'

const tenantStore = useTenantStore()
const loading = ref(false)
const sending = ref(false)
const noticeDialog = ref(false)
const reminderDialog = ref(false)
const notices = ref<Notice[]>([])
const total = ref(0)
const pageNo = ref(1)
const pageSize = 10
const members = ref<MemberOption[]>([])
const departmentOptions = ref<Array<{ id: string; name: string }>>([])

const noticeForm = reactive({ title: '', content: '', targetType: 1, employeeIds: [] as string[] })
const reminderForm = reactive({ type: 2, targetType: 1, departmentId: '', employeeIds: [] as string[], title: '', content: '' })

function flattenDepartments(items: Department[], prefix = ''): Array<{ id: string; name: string }> {
  return items.flatMap((item) => {
    const name = prefix ? `${prefix} / ${item.name}` : item.name
    return [{ id: String(item.id), name }, ...flattenDepartments(item.children || [], name)]
  })
}

async function loadNotices() {
  loading.value = true
  try {
    const result = await getNoticePage({ pageNo: pageNo.value, pageSize })
    notices.value = result.list || []
    total.value = result.total || 0
  } catch {
    notices.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

async function loadOptions() {
  if (!tenantStore.activeTenantId) return
  const [departmentResult, memberResult] = await Promise.allSettled([
    getDepartmentTree(),
    getMemberOptions(tenantStore.activeTenantId),
  ])
  departmentOptions.value = departmentResult.status === 'fulfilled' ? flattenDepartments(departmentResult.value) : []
  members.value = memberResult.status === 'fulfilled' ? memberResult.value : []
}

async function publishNotice() {
  if (!noticeForm.title.trim()) {
    ElMessage.warning('请填写公告标题')
    return
  }
  if (noticeForm.targetType === 2 && !noticeForm.employeeIds.length) {
    ElMessage.warning('请选择公告接收员工')
    return
  }
  sending.value = true
  try {
    await createNotice({
      title: noticeForm.title.trim(),
      content: noticeForm.content.trim(),
      targetType: noticeForm.targetType,
      employeeIds: noticeForm.targetType === 2 ? noticeForm.employeeIds : undefined,
    })
    noticeDialog.value = false
    Object.assign(noticeForm, { title: '', content: '', targetType: 1, employeeIds: [] })
    ElMessage.success('公告已发布并发送给接收员工')
    pageNo.value = 1
    await loadNotices()
  } finally {
    sending.value = false
  }
}

async function sendNoticeReminder() {
  if (reminderForm.targetType === 2 && !reminderForm.departmentId) {
    ElMessage.warning('请选择提醒部门')
    return
  }
  if (reminderForm.targetType === 3 && !reminderForm.employeeIds.length) {
    ElMessage.warning('请选择提醒员工')
    return
  }
  sending.value = true
  try {
    const result = await sendReminder({
      type: reminderForm.type,
      targetType: reminderForm.targetType,
      departmentId: reminderForm.targetType === 2 ? reminderForm.departmentId : undefined,
      employeeIds: reminderForm.targetType === 3 ? reminderForm.employeeIds : undefined,
      title: reminderForm.title.trim() || undefined,
      content: reminderForm.content.trim() || undefined,
    })
    reminderDialog.value = false
    ElMessage.success(`已发送${result.total}条${reminderForm.type === 2 ? '学习' : '考试'}提醒`)
    Object.assign(reminderForm, { type: 2, targetType: 1, departmentId: '', employeeIds: [], title: '', content: '' })
  } finally {
    sending.value = false
  }
}

onMounted(() => {
  loadNotices()
  loadOptions()
})
</script>

<template>
  <div class="flex flex-col gap-8">
    <PageHeader title="公告与提醒" description="发布企业公告，或向员工发送学习和考试提醒。">
      <template #actions>
        <el-button :icon="BellRing" @click="reminderDialog = true">发送提醒</el-button>
        <el-button type="primary" :icon="Plus" @click="noticeDialog = true">发布公告</el-button>
      </template>
    </PageHeader>

    <SurfacePanel title="公告记录" :description="`共 ${total} 条，公告发布后会作为站内消息送达员工`">
      <div v-if="notices.length" class="overflow-x-auto">
      <el-table v-loading="loading" :data="notices" empty-text="暂无公告" class="min-w-[760px]">
        <el-table-column prop="title" label="标题" min-width="190" show-overflow-tooltip />
        <el-table-column label="内容" min-width="280" show-overflow-tooltip>
          <template #default="{ row }">{{ row.content || '—' }}</template>
        </el-table-column>
        <el-table-column label="接收范围" width="120">
          <template #default="{ row }">{{ row.targetType === 2 ? '指定员工' : '全体员工' }}</template>
        </el-table-column>
        <el-table-column label="发布时间" min-width="170" align="right">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ row.createTime || '—' }}</span></template>
        </el-table-column>
      </el-table>
      </div>
      <EmptyState v-else-if="!loading" title="还没有公告" description="发布公告后，接收员工会在消息中心收到通知。">
        <template #action><el-button type="primary" :icon="Megaphone" @click="noticeDialog = true">发布第一条公告</el-button></template>
      </EmptyState>
      <div v-if="total" class="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-divider pt-4 text-xs text-ink-2">
        <span>共 {{ total }} 条</span>
        <el-pagination v-model:current-page="pageNo" :page-size="pageSize" :total="total" layout="prev, pager, next" background hide-on-single-page @current-change="loadNotices" />
      </div>
    </SurfacePanel>

    <el-dialog v-model="noticeDialog" title="发布企业公告" width="min(560px, calc(100vw - 32px))" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="公告标题" required><el-input v-model="noticeForm.title" maxlength="120" show-word-limit placeholder="简明说明公告主题" /></el-form-item>
        <el-form-item label="公告内容"><el-input v-model="noticeForm.content" type="textarea" :rows="5" maxlength="2000" show-word-limit placeholder="填写员工需要了解的内容" /></el-form-item>
        <el-form-item label="接收范围">
          <el-radio-group v-model="noticeForm.targetType">
            <el-radio :value="1">全体员工</el-radio>
            <el-radio :value="2">指定员工</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="noticeForm.targetType === 2" label="接收员工" required>
          <el-select v-model="noticeForm.employeeIds" multiple filterable clearable class="w-full" placeholder="选择员工">
            <el-option v-for="member in members" :key="member.userId" :label="`${member.name}（${member.departmentName || '未分配部门'}）`" :value="member.userId" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer><el-button @click="noticeDialog = false">取消</el-button><el-button type="primary" :loading="sending" @click="publishNotice">发布公告</el-button></template>
    </el-dialog>

    <el-dialog v-model="reminderDialog" title="发送学习或考试提醒" width="min(560px, calc(100vw - 32px))" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="提醒类型">
          <el-radio-group v-model="reminderForm.type"><el-radio :value="2">学习提醒</el-radio><el-radio :value="3">考试提醒</el-radio></el-radio-group>
        </el-form-item>
        <el-form-item label="接收范围">
          <el-radio-group v-model="reminderForm.targetType">
            <el-radio :value="1">全体员工</el-radio>
            <el-radio :value="2">按部门</el-radio>
            <el-radio :value="3">指定员工</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="reminderForm.targetType === 2" label="提醒部门" required>
          <el-select v-model="reminderForm.departmentId" clearable class="w-full" placeholder="选择部门">
            <el-option v-for="department in departmentOptions" :key="department.id" :label="department.name" :value="department.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="reminderForm.targetType === 3" label="提醒员工" required>
          <el-select v-model="reminderForm.employeeIds" multiple filterable clearable class="w-full" placeholder="选择员工">
            <el-option v-for="member in members" :key="member.userId" :label="`${member.name}（${member.departmentName || '未分配部门'}）`" :value="member.userId" />
          </el-select>
        </el-form-item>
        <el-form-item label="标题（选填）"><el-input v-model="reminderForm.title" maxlength="120" placeholder="留空时使用默认标题" /></el-form-item>
        <el-form-item label="提醒内容（选填）"><el-input v-model="reminderForm.content" type="textarea" :rows="3" maxlength="1000" placeholder="留空时使用默认提醒内容" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="reminderDialog = false">取消</el-button><el-button type="primary" :icon="Send" :loading="sending" @click="sendNoticeReminder">发送提醒</el-button></template>
    </el-dialog>
  </div>
</template>
