<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Pencil, Plus, RefreshCw, Search, Trash2 } from 'lucide-vue-next'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import EmptyState from '../../components/ui/EmptyState.vue'
import { createDepartment, deleteDepartment, getDepartmentTree, updateDepartment } from '../../api/user'
import type { Department, DepartmentForm } from '../../api/types'
import { useTenantStore } from '../../stores/tenant'

const tenantStore = useTenantStore()
const loading = ref(false)
const departments = ref<Department[]>([])
const keyword = ref('')
const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref('')
const formRef = ref<FormInstance>()
const form = reactive<DepartmentForm>({ parentId: undefined, name: '' })
const rules: FormRules = { name: [{ required: true, message: '请输入部门名称', trigger: 'blur' }] }

const totalNodes = computed(() => countNodes(departments.value))
const parentOptions = computed(() => toOptions(filterSelfTree(departments.value, editingId.value)))

const displayedTree = computed(() => {
  const term = keyword.value.trim()
  if (!term) return departments.value
  return filterTree(departments.value, term)
})

function countNodes(items: Department[]): number {
  return items.reduce((sum, item) => sum + 1 + countNodes(item.children || []), 0)
}

function toOptions(items: Department[]): Array<{ value: string; label: string; children?: unknown[] }> {
  return items.map((item) => ({
    value: String(item.id),
    label: item.name,
    children: item.children?.length ? toOptions(item.children) : undefined,
  }))
}

function filterSelfTree(items: Department[], id: string): Department[] {
  return items
    .filter((item) => String(item.id) !== id)
    .map((item) => ({ ...item, children: filterSelfTree(item.children || [], id) }))
}

function filterTree(items: Department[], term: string): Department[] {
  return items.flatMap((item) => {
    const children = filterTree(item.children || [], term)
    if (item.name.includes(term) || children.length) return [{ ...item, children }]
    return []
  })
}

async function load() {
  if (!tenantStore.activeTenantId) {
    departments.value = []
    return
  }
  loading.value = true
  try {
    departments.value = await getDepartmentTree()
  } finally {
    loading.value = false
  }
}

function openCreate(parent?: Department) {
  editingId.value = ''
  // 未选择上级时留空，由后端按一级部门处理
  form.parentId = parent ? String(parent.id) : undefined
  form.name = ''
  dialogVisible.value = true
}

function openEdit(row: Department) {
  editingId.value = String(row.id)
  form.parentId = row.parentId && String(row.parentId) !== '0' ? String(row.parentId) : undefined
  form.name = row.name
  dialogVisible.value = true
}

async function save() {
  if (!formRef.value) return
  await formRef.value.validate()
  saving.value = true
  try {
    const payload = { ...form, parentId: form.parentId || '0' }
    if (editingId.value) await updateDepartment(editingId.value, payload)
    else await createDepartment(payload)
    ElMessage.success(editingId.value ? '部门已更新' : '部门已创建')
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function remove(row: Department) {
  await ElMessageBox.confirm(`确定删除部门「${row.name}」吗？`, '删除部门', { type: 'warning' })
  await deleteDepartment(String(row.id))
  ElMessage.success('部门已删除')
  await load()
}

onMounted(load)
watch(() => tenantStore.activeTenantId, load)
</script>

<template>
  <div class="flex flex-col gap-10">
    <PageHeader title="部门" description="维护企业组织树。部门下仍有成员或下级部门时，系统会阻止删除。">
      <template #actions>
        <el-button :icon="RefreshCw" @click="load">刷新</el-button>
        <el-button type="primary" :icon="Plus" :disabled="!tenantStore.activeTenantId" @click="openCreate()">新建部门</el-button>
      </template>
    </PageHeader>

    <section class="grid grid-cols-1 gap-x-10 gap-y-6 sm:grid-cols-3">
      <div>
        <p class="text-[13px] text-ink-2">当前企业</p>
        <p class="mt-1.5 truncate text-[17px] font-semibold text-ink">{{ tenantStore.currentTenant?.name || '未选择' }}</p>
      </div>
      <div>
        <p class="text-[13px] text-ink-2">部门节点</p>
        <p class="mt-1.5 text-[17px] font-semibold tabular-nums text-ink">{{ totalNodes }}</p>
      </div>
      <div>
        <p class="text-[13px] text-ink-2">组织结构</p>
        <p class="mt-1.5 text-[17px] font-semibold text-ink">树形层级</p>
      </div>
    </section>

    <SurfacePanel title="组织架构">
      <template #actions>
        <el-input v-model="keyword" class="w-56 max-sm:w-40" placeholder="搜索部门名称" :prefix-icon="Search" clearable />
      </template>

      <EmptyState v-if="!tenantStore.activeTenantId" title="请先选择企业" description="切换到目标企业后再维护部门。" />
      <div v-else v-loading="loading" class="-mx-2">
        <el-table :data="displayedTree" row-key="id" default-expand-all :tree-props="{ children: 'children' }" empty-text="还没有部门">
          <el-table-column prop="name" label="部门名称" min-width="260" />
          <el-table-column prop="sort" label="排序" width="100">
            <template #default="{ row }">
              <span class="tabular-nums text-ink-2">{{ row.sort }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="240" fixed="right">
            <template #default="{ row }">
              <div class="flex items-center gap-1">
                <el-button text type="primary" :icon="Plus" @click="openCreate(row)">新增下级</el-button>
                <el-button text :icon="Pencil" @click="openEdit(row)">编辑</el-button>
                <el-button text type="danger" :icon="Trash2" @click="remove(row)">删除</el-button>
              </div>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </SurfacePanel>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑部门' : '新建部门'" width="500px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <el-form-item v-if="parentOptions.length" label="上级部门">
          <el-tree-select
            v-model="form.parentId"
            :data="parentOptions"
            check-strictly
            :render-after-expand="false"
            placeholder="不选择表示一级部门"
            clearable
            filterable
            class="w-full"
          />
        </el-form-item>
        <p v-else class="mb-5 text-sm text-ink-3">当前还没有其他部门，本次将创建为一级部门。</p>
        <el-form-item label="部门名称" prop="name">
          <el-input v-model="form.name" placeholder="例如：产品研发中心" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>