<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules, type UploadRequestOptions } from 'element-plus'
import { ArrowLeft, Clapperboard, ClipboardCheck, Pencil, Plus, Trash2 } from 'lucide-vue-next'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import StatusBadge from '../../components/ui/StatusBadge.vue'
import EmptyState from '../../components/ui/EmptyState.vue'
import LoadingState from '../../components/ui/LoadingState.vue'
import { uploadMedia } from '../../api/media'
import { createChapter, createSection, deleteChapter, deleteCourse, deleteSection, getCourse, publishCourse, unpublishCourse, updateChapter, updateCourse, updateSection } from '../../api/course'
import type { Chapter, ChapterForm, CourseDetail, CourseForm, Section, SectionForm } from '../../api/types'

const route = useRoute()
const router = useRouter()
const courseId = computed(() => String(route.params.id))
const loading = ref(false)
const course = ref<CourseDetail | null>(null)
const chapterVisible = ref(false)
const sectionVisible = ref(false)
/** 视频来源：外部链接或本地上传 */
const videoMode = ref<'url' | 'upload'>('url')
const uploading = ref(false)
const uploadTranscodeStatus = ref('')
/** 外部链接视频时长（分钟），保存时换算为秒 */
const durationMinutes = ref(0)
const saving = ref(false)
const courseEditVisible = ref(false)
const courseEditForm = reactive<CourseForm>({ name: '', coverUrl: '', intro: '' })
const chapterFormRef = ref<FormInstance>()
const sectionFormRef = ref<FormInstance>()
const editingSection = ref<Section | null>(null)
const chapterForm = reactive<ChapterForm>({ courseId: '', name: '' })
const sectionForm = reactive<SectionForm>({ courseId: '', chapterId: '', name: '', type: 1, videoUrl: '', duration: 0 })
const chapterRules: FormRules = { name: [{ required: true, message: '请输入章节名称', trigger: 'blur' }] }
const sectionRules: FormRules = {
  name: [{ required: true, message: '请输入小节名称', trigger: 'blur' }],
  type: [{ required: true, message: '请选择类型', trigger: 'change' }],
}

const totalSections = computed(() => course.value?.chapters?.reduce((sum, chapter) => sum + (chapter.sections?.length || 0), 0) || 0)
const statusText = computed(() => course.value?.status === 2 ? '已发布' : course.value?.status === 3 ? '已下架' : '草稿')

async function load() {
  loading.value = true
  try { course.value = await getCourse(courseId.value) } finally { loading.value = false }
}

function openChapter() {
  chapterForm.courseId = courseId.value
  chapterForm.name = ''
  chapterVisible.value = true
}

function openSection(chapter: Chapter) {
  editingSection.value = null
  sectionForm.courseId = courseId.value
  sectionForm.chapterId = String(chapter.id)
  sectionForm.name = ''
  sectionForm.type = 1
  sectionForm.videoUrl = ''
  sectionForm.duration = 0
  videoMode.value = 'url'
  uploading.value = false
  uploadTranscodeStatus.value = ''
  durationMinutes.value = 0
  sectionVisible.value = true
}

async function saveChapter() {
  if (!chapterFormRef.value) return
  await chapterFormRef.value.validate()
  saving.value = true
  try {
    await createChapter(chapterForm)
    ElMessage.success('章节已添加')
    chapterVisible.value = false
    await load()
  } finally { saving.value = false }
}

/** 上传视频文件，成功后把返回地址写入小节。 */
async function handleUpload(options: UploadRequestOptions) {
  uploading.value = true
  try {
    const file = options.file as File
    // 先读取本地视频时长，完成判定依赖它
    sectionForm.duration = await readVideoDuration(file)
    const media = await uploadMedia(file, 'video')
    sectionForm.videoUrl = media.playbackUrl || media.url
    uploadTranscodeStatus.value = media.transcodeStatus || ''
    durationMinutes.value = sectionForm.duration ? Math.round((sectionForm.duration / 60) * 10) / 10 : 0
    if (media.transcodeStatus === 'PROCESSING') {
      ElMessage.success('视频已上传，正在后台转码和加密')
    } else {
      ElMessage.success('视频已上传')
    }
  } finally {
    uploading.value = false
  }
}

/** 读取本地视频文件的时长（秒），失败时返回 0。 */
function readVideoDuration(file: File): Promise<number> {
  return new Promise((resolve) => {
    const url = URL.createObjectURL(file)
    const video = document.createElement('video')
    video.preload = 'metadata'
    video.onloadedmetadata = () => {
      URL.revokeObjectURL(url)
      resolve(Number.isFinite(video.duration) ? Math.round(video.duration) : 0)
    }
    video.onerror = () => {
      URL.revokeObjectURL(url)
      resolve(0)
    }
    video.src = url
  })
}

async function saveSection() {
  if (!sectionFormRef.value) return
  await sectionFormRef.value.validate()
  // 外部链接视频按分钟填写，保存时换算为秒
  if (sectionForm.type === 1 && videoMode.value === 'url') {
    const originalMinutes = editingSection.value
      ? Math.round(((editingSection.value.duration || 0) / 60) * 10) / 10
      : null
    // 未修改显示的分钟数时保留原始秒数，避免编辑名称时因四舍五入改变时长
    if (originalMinutes === null || durationMinutes.value !== originalMinutes) {
      sectionForm.duration = Math.round((durationMinutes.value || 0) * 60)
    }
  }
  saving.value = true
  try {
    const payload: SectionForm = {
      ...sectionForm,
      videoUrl: sectionForm.type === 1 ? sectionForm.videoUrl : '',
      sort: editingSection.value?.sort,
    }
    if (editingSection.value) {
      const sectionId = String(editingSection.value.id)
      await updateSection(sectionId, payload)
      ElMessage.success('小节内容已更新')
      sectionVisible.value = false
      editingSection.value = null
      await load()
      return
    }

    const sectionId = await createSection(payload)
    ElMessage.success('小节已添加')
    sectionVisible.value = false
    if (sectionForm.type === 2) {
      // 考试小节创建后直接进入题目编写
      router.push(`/admin/courses/${courseId.value}/exams/${sectionId}`)
      return
    }
    await load()
  } finally { saving.value = false }
}

async function publish() {
  await publishCourse(courseId.value)
  ElMessage.success('课程已发布')
  await load()
}

function openCourseEdit() {
  if (!course.value) return
  courseEditForm.name = course.value.name
  courseEditForm.coverUrl = course.value.coverUrl
  courseEditForm.intro = course.value.intro
  courseEditVisible.value = true
}

async function saveCourse() {
  saving.value = true
  try {
    await updateCourse(courseId.value, { ...courseEditForm })
    ElMessage.success('课程信息已更新')
    courseEditVisible.value = false
    await load()
  } finally { saving.value = false }
}

async function unpublish() {
  await unpublishCourse(courseId.value)
  ElMessage.success('课程已下架')
  await load()
}

async function removeCourse() {
  await ElMessageBox.confirm('仅草稿或已下架课程可删除，确定继续？', '删除课程', { type: 'warning' })
  await deleteCourse(courseId.value)
  ElMessage.success('课程已删除')
  router.replace('/admin/courses')
}

async function editChapter(chapter: Chapter) {
  const { value } = await ElMessageBox.prompt('章节名称', '编辑章节', { inputValue: chapter.name })
  await updateChapter(String(chapter.id), { courseId: courseId.value, name: value, sort: chapter.sort })
  ElMessage.success('章节已更新')
  await load()
}

async function removeChapter(chapter: Chapter) {
  await ElMessageBox.confirm(`删除章节「${chapter.name}」？章节下不能有小节。`, '删除章节', { type: 'warning' })
  await deleteChapter(String(chapter.id))
  ElMessage.success('章节已删除')
  await load()
}

function editSection(section: Section) {
  if (section.type === 2) {
    router.push(`/admin/courses/${courseId.value}/exams/${section.id}`)
    return
  }

  editingSection.value = section
  sectionForm.courseId = courseId.value
  sectionForm.chapterId = String(section.chapterId)
  sectionForm.name = section.name
  sectionForm.type = section.type
  sectionForm.videoUrl = section.videoUrl || ''
  sectionForm.duration = section.duration || 0
  // 视频地址统一按链接方式回显；若要替换本地视频，可切换到上传方式。
  videoMode.value = 'url'
  uploading.value = false
  durationMinutes.value = Math.round(((section.duration || 0) / 60) * 10) / 10
  sectionVisible.value = true
}

async function removeSection(section: Section) {
  await ElMessageBox.confirm(`删除小节「${section.name}」？`, '删除小节', { type: 'warning' })
  await deleteSection(String(section.id))
  ElMessage.success('小节已删除')
  await load()
}

function formatDuration(seconds: number) {
  if (!seconds) return '–'
  return `${Math.floor(seconds / 60)}分${seconds % 60 ? `${seconds % 60}秒` : ''}`
}

onMounted(load)
</script>


<template>
  <div class="flex flex-col gap-10">
    <button type="button" class="-mb-4 flex w-fit items-center gap-1.5 text-sm text-ink-2 transition-colors hover:text-ink" @click="router.push('/admin/courses')">
      <ArrowLeft :size="16" :stroke-width="1.8" />
      返回课程
    </button>

    <LoadingState v-if="loading && !course" />

    <template v-else-if="course">
      <PageHeader :title="course.name" :description="course.intro || '暂无课程简介'">
        <template #actions>
          <StatusBadge :tone="course.status === 2 ? 'positive' : 'neutral'">{{ statusText }}</StatusBadge>
          <el-button @click="openCourseEdit">编辑信息</el-button>
          <el-button v-if="course.status !== 2" type="primary" @click="publish">发布课程</el-button>
          <el-button v-else @click="unpublish">下架课程</el-button>
        </template>
      </PageHeader>

      <dl class="flex flex-wrap gap-x-10 gap-y-4">
        <div>
          <dt class="text-[13px] text-ink-2">章节</dt>
          <dd class="mt-1 text-[17px] font-semibold tabular-nums text-ink">{{ course.chapters?.length || 0 }}</dd>
        </div>
        <div>
          <dt class="text-[13px] text-ink-2">小节</dt>
          <dd class="mt-1 text-[17px] font-semibold tabular-nums text-ink">{{ totalSections }}</dd>
        </div>
        <div>
          <dt class="text-[13px] text-ink-2">发布时间</dt>
          <dd class="mt-1 text-[17px] font-semibold tabular-nums text-ink">{{ course.publishTime || '尚未发布' }}</dd>
        </div>
      </dl>

      <SurfacePanel title="课程结构" description="按章节组织视频与考试小节">
        <template #actions>
          <el-button :icon="Plus" @click="openChapter">添加章节</el-button>
        </template>

        <div v-if="course.chapters?.length" class="divide-y divide-divider">
          <section v-for="chapter in course.chapters" :key="chapter.id" class="py-5 first:pt-0 last:pb-0">
            <header class="flex flex-wrap items-center gap-3">
              <div class="min-w-0 flex-1">
                <h3 class="text-[15px] font-semibold text-ink">{{ chapter.name }}</h3>
                <p class="mt-0.5 text-xs text-ink-3">{{ chapter.sections?.length || 0 }} 个小节</p>
              </div>
              <div class="flex items-center gap-1">
                <el-button text :icon="Plus" @click="openSection(chapter)">添加小节</el-button>
                <el-button text :icon="Pencil" @click="editChapter(chapter)">编辑名称</el-button>
                <el-button text type="danger" :icon="Trash2" @click="removeChapter(chapter)">删除</el-button>
              </div>
            </header>

            <ul v-if="chapter.sections?.length" class="mt-3 divide-y divide-divider rounded-[12px] bg-canvas px-4">
              <li v-for="section in chapter.sections" :key="section.id" class="flex flex-wrap items-center gap-3 py-3">
                <span class="grid size-8 shrink-0 place-items-center rounded-full bg-surface text-ink-2">
                  <Clapperboard v-if="section.type === 1" :size="15" :stroke-width="1.8" />
                  <ClipboardCheck v-else :size="15" :stroke-width="1.8" />
                </span>
                <div class="min-w-0 flex-1">
                  <p class="truncate text-[14px] font-medium text-ink">{{ section.name }}</p>
                  <p class="text-xs text-ink-3">{{ section.type === 1 ? '视频' : '考试' }} · {{ formatDuration(section.duration) }}</p>
                </div>
                <span class="text-xs tabular-nums text-ink-3">排序 {{ section.sort }}</span>
                <div class="flex items-center gap-1">
                  <el-button text size="small" @click="editSection(section)">{{ section.type === 2 ? '编辑考试' : '编辑内容' }}</el-button>
                  <el-button text size="small" type="danger" @click="removeSection(section)">删除</el-button>
                </div>
              </li>
            </ul>
            <p v-else class="mt-3 text-sm text-ink-3">本章节还没有小节，先添加视频或考试内容。</p>
          </section>
        </div>
        <EmptyState v-else title="课程还没有章节" description="从添加第一个章节开始编排内容。">
          <template #action>
            <el-button type="primary" :icon="Plus" @click="openChapter">添加章节</el-button>
          </template>
        </EmptyState>
      </SurfacePanel>

      <div class="flex flex-wrap items-center gap-3 border-t border-divider pt-6">
        <p class="mr-auto text-sm text-ink-3">仅草稿或已下架的课程可以删除。</p>
        <el-button v-if="course.status !== 2" type="danger" plain @click="removeCourse">删除课程</el-button>
      </div>
    </template>

    <el-dialog v-model="courseEditVisible" title="编辑课程" width="520px">
      <el-form label-position="top">
        <el-form-item label="课程名称"><el-input v-model="courseEditForm.name" /></el-form-item>
        <el-form-item label="封面地址"><el-input v-model="courseEditForm.coverUrl" /></el-form-item>
        <el-form-item label="课程简介"><el-input v-model="courseEditForm.intro" type="textarea" :rows="4" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="courseEditVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveCourse">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="chapterVisible" title="添加章节" width="480px">
      <el-form ref="chapterFormRef" :model="chapterForm" :rules="chapterRules" label-position="top">
        <el-form-item label="章节名称" prop="name"><el-input v-model="chapterForm.name" placeholder="例如：第一章 安全基础" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="chapterVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveChapter">保存章节</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="sectionVisible" :title="editingSection ? '编辑小节内容' : '添加小节'" width="560px">
      <el-form ref="sectionFormRef" :model="sectionForm" :rules="sectionRules" label-position="top">
        <el-form-item label="小节名称" prop="name"><el-input v-model="sectionForm.name" placeholder="例如：灭火器使用方法" /></el-form-item>
        <el-form-item v-if="!editingSection" label="内容类型" prop="type">
          <el-radio-group v-model="sectionForm.type">
            <el-radio-button :value="1">视频</el-radio-button>
            <el-radio-button :value="2">考试</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="sectionForm.type === 1" label="视频来源">
          <el-radio-group v-model="videoMode">
            <el-radio-button value="url">外部链接</el-radio-button>
            <el-radio-button value="upload">上传视频</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="sectionForm.type === 1 && videoMode === 'url'" label="视频地址">
          <el-input v-model="sectionForm.videoUrl" placeholder="支持 mp4/webm 直链，或 B 站视频页地址" />
        </el-form-item>
        <el-form-item v-if="sectionForm.type === 1 && videoMode === 'url'" label="视频时长（分钟）">
          <el-input-number v-model="durationMinutes" :min="0" :max="600" :precision="1" :controls="false" class="!w-40" />
          <span class="ml-2 text-xs text-ink-3">用于判断员工是否看完，0 表示不限制</span>
        </el-form-item>
        <el-form-item v-if="sectionForm.type === 1 && videoMode === 'upload'" label="上传视频">
          <div class="flex w-full flex-col gap-2">
            <el-upload :show-file-list="false" :http-request="handleUpload" accept="video/*">
              <el-button :loading="uploading">选择视频文件</el-button>
            </el-upload>
            <p v-if="sectionForm.videoUrl" class="break-all text-xs text-ink-3">已上传：{{ sectionForm.videoUrl }}</p>
            <p v-if="uploadTranscodeStatus === 'PROCESSING'" class="text-xs text-ink-3">视频正在后台转码并加密；保存课程后，员工端会在转码完成时自动获得播放地址。</p>
            <p v-else-if="uploadTranscodeStatus === 'FAILED'" class="text-xs text-danger">视频转码失败，请检查媒体服务的 FFmpeg 配置后重新上传。</p>
          </div>
        </el-form-item>
        <el-form-item v-if="sectionForm.type === 2" label="时长（秒）"><el-input-number v-model="sectionForm.duration" :min="0" :step="30" class="!w-40" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="sectionVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" :disabled="uploading" @click="saveSection">{{ editingSection ? '保存修改' : '保存小节' }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>
