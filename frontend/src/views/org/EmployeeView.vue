<script setup lang="ts">

import { computed, onMounted, reactive, ref, watch } from 'vue'

import { ElMessage, ElMessageBox } from 'element-plus'

import { Pencil, RefreshCw, Search, Upload } from 'lucide-vue-next'

import PageHeader from '../../components/ui/PageHeader.vue'

import SurfacePanel from '../../components/ui/SurfacePanel.vue'

import StatusBadge from '../../components/ui/StatusBadge.vue'

import EmptyState from '../../components/ui/EmptyState.vue'

import { getRolePage } from '../../api/auth'

import { getDepartmentTree, getMemberPage, getUser, importMembers, removeMember, resetMemberPassword, updateMember } from '../../api/user'

import type { Department, Member, MemberForm, Role, UserInfo } from '../../api/types'

import { useTenantStore } from '../../stores/tenant'



interface MemberRow extends Member {

  name: string

  phone: string

  departmentName: string

  roleName: string

}



const tenantStore = useTenantStore()

const loading = ref(false)

const rows = ref<MemberRow[]>([])

const total = ref(0)

const pageNo = ref(1)

const pageSize = ref(20)

const keyword = ref('')

const departments = ref<Department[]>([])

const roles = ref<Role[]>([])

const editVisible = ref(false)

const importVisible = ref(false)

const importText = ref('')

const importing = ref(false)

const saving = ref(false)

const editing = ref<MemberRow | null>(null)

const editForm = reactive<MemberForm>({ departmentId: undefined, roleId: undefined, status: 1 })



const filteredRows = computed(() => {

  const term = keyword.value.trim().toLowerCase()

  if (!term) return rows.value

  return rows.value.filter((row) => `${row.name}${row.phone}${row.userId}${row.departmentName}`.toLowerCase().includes(term))

})



const departmentOptions = computed(() => {

  const result: Array<{ value: string; label: string; depth: number }> = []

  const walk = (items: Department[], depth: number) => {

    items.forEach((item) => {

      result.push({ value: String(item.id), label: `${'　'.repeat(depth)}${item.name}`, depth })

      walk(item.children || [], depth + 1)

    })

  }

  walk(departments.value, 0)

  return result

})



const departmentNameMap = computed(() => new Map(departmentOptions.value.map((item) => [item.value, item.label.trim()])))

const roleNameMap = computed(() => new Map(roles.value.map((item) => [String(item.id), item.name])))



async function loadMeta() {

  const [deptData, rolePage] = await Promise.all([getDepartmentTree(), getRolePage({ pageNo: 1, pageSize: 100 })])

  departments.value = deptData

  roles.value = rolePage.list

}



async function load() {

  if (!tenantStore.activeTenantId) {

    rows.value = []

    total.value = 0

    return

  }

  loading.value = true

  try {

    const page = await getMemberPage({ pageNo: pageNo.value, pageSize: pageSize.value })

    total.value = page.total

    const enriched = await Promise.all(page.list.map(async (member) => {

      let user: UserInfo | undefined

      try { user = await getUser(String(member.userId)) } catch { user = undefined }

      return {

        ...member,

        name: user?.name || `员工 ${member.userId}`,

        phone: user?.phone || '–',

        departmentName: member.departmentId ? departmentNameMap.value.get(String(member.departmentId)) || '未知部门' : '未分配',

        roleName: member.roleId ? roleNameMap.value.get(String(member.roleId)) || `角色 ${member.roleId}` : '未设置',

      } as MemberRow

    }))

    rows.value = enriched

  } finally {

    loading.value = false

  }

}



async function reloadAll() {

  await loadMeta()

  await load()

  ElMessage.success('员工数据已刷新')

}



function openEdit(row: MemberRow) {

  editing.value = row

  editForm.departmentId = row.departmentId ? String(row.departmentId) : undefined

  editForm.roleId = row.roleId ? String(row.roleId) : undefined

  editForm.status = row.status

  editVisible.value = true

}



async function save() {

  if (!editing.value) return

  saving.value = true

  try {

    await updateMember(String(editing.value.id), { ...editForm })

    ElMessage.success('成员资料已更新')

    editVisible.value = false

    await load()

  } finally {

    saving.value = false

  }

}



async function submitImport() {

  const members = importText.value.split(/\r?\n/).map((line) => line.trim()).filter(Boolean).map((line) => {

    const [name, phone, departmentId, roleId, employeeNo, password] = line.split(',').map((item) => item.trim())

    return { name, phone, departmentId: departmentId || undefined, roleId: roleId || undefined, employeeNo: employeeNo || undefined, password: password || undefined }

  })

  if (!members.length || members.some((item) => !item.name || !item.phone)) {

    ElMessage.warning('每行至少填写姓名和手机号')

    return

  }

  importing.value = true

  try {

    const result = await importMembers({ members })

    ElMessage.success(`导入完成：成功 ${result.success}，跳过 ${result.skipped}，失败 ${result.failed}`)

    if (result.errors?.length) ElMessage.warning(result.errors.slice(0, 3).join('；'))

    importVisible.value = false

    importText.value = ''

    await load()

  } finally {

    importing.value = false

  }

}



async function resetPassword(row: MemberRow) {

  const { value } = await ElMessageBox.prompt(`为「${row.name}」设置新密码`, '重置密码', {

    inputPlaceholder: '至少 6 位',

    inputValidator: (value) => Boolean(value && value.length >= 6) || '密码至少 6 位',

  })

  await resetMemberPassword(String(row.id), value)

  ElMessage.success('密码已重置，原登录会话已失效')

}



async function remove(row: MemberRow) {

  await ElMessageBox.confirm(`确定将「${row.name}」移出当前企业吗？`, '移出成员', { type: 'warning' })

  await removeMember(String(row.id))

  ElMessage.success('成员已移出')

  await load()

}



function onPageChange(value: number) {

  pageNo.value = value

  load()

}



onMounted(async () => {

  await loadMeta()

  await load()

})

watch(() => tenantStore.activeTenantId, async () => {

  pageNo.value = 1

  await loadMeta()

  await load()

})

</script>

<template>
  <div class="flex flex-col gap-10">
    <PageHeader title="员工" description="查看已入企成员，调整所属部门与角色，或停用、移出成员。">
      <template #actions>
        <el-button :icon="Upload" @click="importVisible = true">批量导入</el-button>
        <el-button :icon="RefreshCw" @click="reloadAll">刷新</el-button>
      </template>
    </PageHeader>

    <SurfacePanel title="企业成员" :description="`共 ${total} 人`">
      <template #actions>
        <el-input v-model="keyword" class="w-64 max-sm:w-40" placeholder="搜索姓名、手机号或部门" :prefix-icon="Search" clearable />
      </template>

      <EmptyState v-if="!tenantStore.activeTenantId" title="请先选择企业" description="选择企业后才能查看成员。" />
      <div v-else v-loading="loading" class="-mx-2">
        <el-table v-if="filteredRows.length" :data="filteredRows" empty-text="当前企业还没有员工">
          <el-table-column label="员工" min-width="200">
            <template #default="{ row }">
              <div class="flex items-center gap-3">
                <span class="grid size-9 shrink-0 place-items-center rounded-full bg-accent-soft text-sm font-semibold text-accent">{{ row.name.slice(0, 1) }}</span>
                <div class="min-w-0">
                  <p class="truncate text-[14px] font-medium text-ink">{{ row.name }}</p>
                  <p class="truncate text-xs tabular-nums text-ink-3">{{ row.phone }}</p>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="departmentName" label="所属部门" min-width="150">
            <template #default="{ row }"><span class="text-ink-2">{{ row.departmentName }}</span></template>
          </el-table-column>
          <el-table-column prop="roleName" label="角色" min-width="120">
            <template #default="{ row }"><span class="text-ink-2">{{ row.roleName }}</span></template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <StatusBadge :tone="row.status === 1 ? 'positive' : 'neutral'">{{ row.status === 1 ? '正常' : '停用' }}</StatusBadge>
            </template>
          </el-table-column>
          <el-table-column prop="joinTime" label="入企时间" width="180">
            <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ row.joinTime }}</span></template>
          </el-table-column>
          <el-table-column label="操作" width="230" fixed="right">
            <template #default="{ row }">
              <div class="flex items-center gap-1">
                <el-button text type="primary" :icon="Pencil" @click="openEdit(row)">编辑</el-button>
                <el-button text @click="resetPassword(row)">重置密码</el-button>
                <el-button text type="danger" @click="remove(row)">移出</el-button>
              </div>
            </template>
          </el-table-column>
        </el-table>
        <EmptyState v-else title="当前企业还没有员工" description="使用批量导入添加员工，或让员工通过邀请码入企。" />

        <el-pagination v-if="total > pageSize" layout="prev, pager, next, total" :total="total" :page-size="pageSize" :current-page="pageNo" class="mt-4" @current-change="onPageChange" />
      </div>
    </SurfacePanel>

    <el-dialog v-model="importVisible" title="批量导入成员" width="620px">
      <p class="mb-4 text-sm leading-relaxed text-ink-2">每行格式：姓名,手机号[,部门ID,角色ID,工号,初始密码]。新建员工账号时需填写至少 6 位初始密码；已有账号可留空。</p>
      <el-input v-model="importText" type="textarea" :rows="9" placeholder="张三,手机号,,,,初始密码&#10;李四,手机号,,,,初始密码" />
      <template #footer>
        <el-button @click="importVisible = false">取消</el-button>
        <el-button type="primary" :loading="importing" @click="submitImport">开始导入</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editVisible" title="编辑成员" width="520px">
      <div v-if="editing" class="mb-6 flex items-center gap-3 rounded-[12px] bg-canvas p-4">
        <span class="grid size-10 place-items-center rounded-full bg-accent-soft text-sm font-semibold text-accent">{{ editing.name.slice(0, 1) }}</span>
        <div class="min-w-0">
          <p class="truncate text-[15px] font-semibold text-ink">{{ editing.name }}</p>
          <p class="truncate text-xs tabular-nums text-ink-3">{{ editing.phone }} · 用户 ID {{ editing.userId }}</p>
        </div>
      </div>
      <el-form label-position="top">
        <el-form-item label="所属部门">
          <el-select v-model="editForm.departmentId" clearable placeholder="未分配" class="w-full">
            <el-option v-for="item in departmentOptions" :key="item.value" :value="item.value" :label="item.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="editForm.roleId" clearable placeholder="未设置" class="w-full">
            <el-option v-for="role in roles" :key="role.id" :value="String(role.id)" :label="role.name" />
          </el-select>
        </el-form-item>
        <el-form-item label="账号状态">
          <el-radio-group v-model="editForm.status">
            <el-radio-button :value="1">正常</el-radio-button>
            <el-radio-button :value="0">停用</el-radio-button>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>
