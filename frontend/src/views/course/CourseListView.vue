<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { BookOpen, Plus, RefreshCw, Search } from 'lucide-vue-next'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import StatusBadge from '../../components/ui/StatusBadge.vue'
import EmptyState from '../../components/ui/EmptyState.vue'
import { createCourse, getCoursePage, publishCourse } from '../../api/course'
import type { Course, CourseForm } from '../../api/types'
import { useTenantStore } from '../../stores/tenant'

const router = useRouter()
const tenantStore = useTenantStore()
const loading = ref(false)
const courses = ref<Course[]>([])
const total = ref(0)
const pageNo = ref(1)
const pageSize = ref(12)
const keyword = ref('')
const createVisible = ref(false)
const creating = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<CourseForm>({ name: '', intro: '', coverUrl: '' })
const rules: FormRules = { name: [{ required: true, message: '请输入课程名称', trigger: 'blur' }] }

const filtered = computed(() => {
  const term = keyword.value.trim().toLowerCase()
  return term ? courses.value.filter((item) => `${item.name}${item.intro || ''}`.toLowerCase().includes(term)) : courses.value
})

function statusMeta(status: number) {
  if (status === 2) return { label: '已发布', type: 'success' as const }
  if (status === 3) return { label: '已下架', type: 'info' as const }
  if (status === 1) return { label: '待审核', type: 'warning' as const }
  return { label: '草稿', type: 'info' as const }
}

async function load() {
  if (!tenantStore.activeTenantId) { courses.value = []; total.value = 0; return }
  loading.value = true
  try {
    const page = await getCoursePage({ pageNo: pageNo.value, pageSize: pageSize.value })
    courses.value = page.list
    total.value = page.total
  } finally { loading.value = false }
}

async function submitCreate() {
  if (!formRef.value) return
  await formRef.value.validate()
  creating.value = true
  try {
    const id = await createCourse(form)
    ElMessage.success('课程已创建，继续添加章节和小节')
    createVisible.value = false
    router.push(`/courses/${id}`)
  } finally { creating.value = false }
}

async function publish(course: Course) {
  await publishCourse(String(course.id))
  ElMessage.success('课程已发布')
  await load()
}

function onPageChange(value: number) { pageNo.value = value; load() }
onMounted(load)
watch(() => tenantStore.activeTenantId, () => { pageNo.value = 1; load() })
</script>


<template>
  <div class="flex flex-col gap-10">
    <PageHeader title="课程" description="创建课程后进入编排页添加章节、视频小节和考试小节。发布后的课程可进入推送流程。">
      <template #actions>
        <el-button :icon="RefreshCw" @click="load">刷新</el-button>
        <el-button type="primary" :icon="Plus" :disabled="!tenantStore.activeTenantId" @click="createVisible = true">新建课程</el-button>
      </template>
    </PageHeader>

    <div class="flex flex-wrap items-center justify-between gap-4">
      <p class="text-sm text-ink-2">共 <span class="font-semibold tabular-nums text-ink">{{ total }}</span> 门课程</p>
      <el-input v-model="keyword" class="w-72 max-sm:w-full" placeholder="搜索课程名称或简介" :prefix-icon="Search" clearable />
    </div>

    <EmptyState v-if="!tenantStore.activeTenantId" title="请先选择企业" description="课程属于具体企业空间。" />

    <div v-else v-loading="loading">
      <ul v-if="filtered.length" class="grid grid-cols-1 gap-6 md:grid-cols-2 xl:grid-cols-3">
        <li v-for="course in filtered" :key="course.id">
          <SurfacePanel>
            <div class="flex items-start justify-between gap-4">
              <div class="flex min-w-0 items-start gap-4">
                <span class="grid size-11 shrink-0 place-items-center rounded-[12px] bg-accent-soft text-accent">
                  <BookOpen :size="20" :stroke-width="1.8" />
                </span>
                <div class="min-w-0">
                  <h2 class="truncate text-[16px] font-semibold text-ink">{{ course.name }}</h2>
                  <p class="mt-1.5 line-clamp-2 text-sm leading-relaxed text-ink-2">{{ course.intro || '暂无课程简介' }}</p>
                </div>
              </div>
              <StatusBadge class="shrink-0" :tone="course.status === 2 ? 'positive' : course.status === 3 ? 'neutral' : 'caution'">{{ statusMeta(course.status).label }}</StatusBadge>
            </div>
            <p class="mt-4 text-xs tabular-nums text-ink-3">创建于 {{ course.createTime?.slice(0, 10) || '–' }}</p>
            <div class="mt-5 flex items-center gap-2 border-t border-divider pt-4">
              <el-button @click="router.push(`/admin/courses/${course.id}`)">编排内容</el-button>
              <el-button v-if="course.status !== 2" type="primary" plain @click="publish(course)">发布</el-button>
            </div>
          </SurfacePanel>
        </li>
      </ul>
      <EmptyState v-else-if="!keyword" title="还没有课程" description="创建第一门课程，之后即可添加章节、视频与测验。">
        <template #action>
          <el-button type="primary" :icon="Plus" @click="createVisible = true">新建课程</el-button>
        </template>
      </EmptyState>
      <EmptyState v-else title="没有匹配的课程" description="换个关键词试试。" />

      <el-pagination v-if="total > pageSize" layout="prev, pager, next, total" :total="total" :page-size="pageSize" :current-page="pageNo" class="mt-8" @current-change="onPageChange" />
    </div>

    <el-dialog v-model="createVisible" title="新建课程" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <el-form-item label="课程名称" prop="name"><el-input v-model="form.name" placeholder="例如：消防安全基础" /></el-form-item>
        <el-form-item label="课程简介"><el-input v-model="form.intro" type="textarea" :rows="4" placeholder="简要说明培训目标与适用人群" /></el-form-item>
        <el-form-item label="封面地址"><el-input v-model="form.coverUrl" placeholder="选填，图片地址" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="submitCreate">创建并编排</el-button>
      </template>
    </el-dialog>
  </div>
</template>