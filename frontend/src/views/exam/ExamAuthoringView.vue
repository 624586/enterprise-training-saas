<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { ArrowLeft, Pencil, Plus, Save } from 'lucide-vue-next'
import { createExam, createQuestion, getExamForAuthoring, getQuestionForEditing, getQuestionPage, updateExam, updateQuestion } from '../../api/exam'
import type { ExamQuestion, ExamTake, Question, QuestionForm } from '../../api/types'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import StatusBadge from '../../components/ui/StatusBadge.vue'
import EmptyState from '../../components/ui/EmptyState.vue'

const route = useRoute()
const router = useRouter()
const courseId = computed(() => String(route.params.id))
const sectionId = computed(() => String(route.params.sectionId))

const loading = ref(false)
const saving = ref(false)
const questions = ref<Question[]>([])
const existingExamQuestions = ref<ExamQuestion[]>([])
const existingExam = ref<ExamTake | null>(null)
const total = ref(0)
const selectedIds = ref<string[]>([])
const questionVisible = ref(false)
const questionLoading = ref(false)
const editingQuestionId = ref<string | null>(null)
const questionFormRef = ref<FormInstance>()

/** 组卷信息。 */
const examForm = reactive({ name: '课后测验', type: 1, duration: 0 })
/** 当前题库页与原试卷题目合并，确保原先选中的题目都能看到。 */
const availableQuestions = computed<Question[]>(() => {
  const byId = new Map<string, Question>()
  for (const question of existingExamQuestions.value) byId.set(String(question.id), question)
  for (const question of questions.value) byId.set(String(question.id), question)
  return Array.from(byId.values())
})
const bankQuestionIds = computed(() => new Set(questions.value.map((question) => String(question.id))))
const missingQuestionIds = computed(() => {
  const availableIds = new Set(availableQuestions.value.map((question) => String(question.id)))
  return selectedIds.value.filter((id) => !availableIds.has(id))
})
/** 新建题目表单。 */
const questionForm = reactive<QuestionForm>({
  name: '',
  type: 1,
  difficulty: 1,
  score: 5,
  options: [],
  answer: '',
  analysis: '',
})
/** 选择题选项按 A、B、C、D 分行录入，默认展示四项。 */
const optionContents = ref<string[]>(['', '', '', ''])
/** 单选题正确答案。 */
const answerSingle = ref('')
/** 多选题与不定项正确答案。 */
const answerMultiple = ref<string[]>([])
/** 判断题答案 */
const judgeAnswer = ref('')

/** 截取最后一个已填写选项之前的内容，保留中间空项以便校验顺序。 */
const optionLines = computed(() => {
  const contents = optionContents.value.map(cleanOptionPrefix)
  let lastFilledIndex = contents.length - 1
  while (lastFilledIndex >= 0 && !contents[lastFilledIndex]) lastFilledIndex -= 1
  return contents.slice(0, lastFilledIndex + 1)
})
const hasOptionGap = computed(() => optionLines.value.some((option) => !option))

const typeOptions = [
  { value: 1, label: '单选题' },
  { value: 2, label: '多选题' },
  { value: 3, label: '不定项' },
  { value: 4, label: '判断题' },
  { value: 5, label: '主观题' },
]
const rules: FormRules = {
  name: [{ required: true, message: '请输入题干', trigger: 'blur' }],
  type: [{ required: true, message: '请选择题型', trigger: 'change' }],
}

/** 选项字母，和员工答题页的答案格式保持一致。 */
function optionLetter(index: number) {
  return index < 26 ? String.fromCharCode(65 + index) : String(index + 1)
}

/** 去除选项中手动填写的字母序号，避免保存后展示成 A. A.选项。 */
function cleanOptionPrefix(line: string) {
  return line.replace(/^\s*[A-Za-z][.．、)]\s*/, '').trim()
}

/** 选择题类型。 */
function isChoiceType(type: number) {
  return type === 1 || type === 2 || type === 3
}

/** 选项预览文案：按当前顺序生成字母。 */
function optionLabel(index: number, line: string) {
  return `${optionLetter(index)}. ${cleanOptionPrefix(line)}`
}

/** 添加一个可填写的选项，最多支持 A 到 Z。 */
function addChoiceOption() {
  if (optionContents.value.length >= 26) {
    ElMessage.warning('最多支持 26 个选项')
    return
  }
  optionContents.value.push('')
}

/** 题型文案。 */
function typeLabel(type: number) {
  return typeOptions.find((item) => item.value === type)?.label || `类型 ${type}`
}

function removeMissingQuestion(id: string) {
  selectedIds.value = selectedIds.value.filter((selectedId) => selectedId !== id)
}

/** 刷新题库列表，不重置正在编辑的组卷信息。 */
async function refreshQuestionBank() {
  const page = await getQuestionPage({ pageNo: 1, pageSize: 200 })
  questions.value = page.list
  total.value = page.total
}

/** 加载题库与当前小节已保存的试卷。 */
async function load() {
  loading.value = true
  try {
    const [page, exam] = await Promise.all([
      getQuestionPage({ pageNo: 1, pageSize: 200 }),
      getExamForAuthoring(sectionId.value),
    ])
    questions.value = page.list
    total.value = page.total
    existingExam.value = exam
    existingExamQuestions.value = exam?.questions || []
    if (exam) {
      examForm.name = exam.name
      examForm.type = exam.type || 1
      examForm.duration = exam.duration || 0
      selectedIds.value = (exam.questionIds || exam.questions.map((question) => String(question.id))).map(String)
    } else {
      examForm.name = '课后测验'
      examForm.type = 1
      examForm.duration = 0
      selectedIds.value = []
    }
  } finally {
    loading.value = false
  }
}

/** 清空题目表单与答案控件。 */
function resetQuestionForm() {
  Object.assign(questionForm, { name: '', type: 1, difficulty: 1, score: 5, options: [], answer: '', analysis: '' })
  optionContents.value = ['', '', '', '']
  answerSingle.value = ''
  answerMultiple.value = []
  judgeAnswer.value = ''
}

/** 打开新建题目对话框。 */
function openQuestion() {
  editingQuestionId.value = null
  resetQuestionForm()
  questionVisible.value = true
}

/** 读取完整题目内容并打开编辑对话框。 */
async function openEditQuestion(item: Question) {
  editingQuestionId.value = String(item.id)
  resetQuestionForm()
  questionVisible.value = true
  questionLoading.value = true
  try {
    const detail = await getQuestionForEditing(String(item.id))
    const answer = (detail.answer || '').trim()
    Object.assign(questionForm, {
      name: detail.name,
      type: detail.type || 1,
      difficulty: detail.difficulty || 1,
      score: detail.score || 5,
      options: detail.options || [],
      answer: detail.type === 5 ? answer : '',
      analysis: detail.analysis || '',
    })
    optionContents.value = (detail.options || []).map(cleanOptionPrefix)
    while (optionContents.value.length < 4) optionContents.value.push('')
    if (detail.type === 1) {
      answerSingle.value = answer.toUpperCase()
    } else if (detail.type === 2 || detail.type === 3) {
      answerMultiple.value = answer.split(',').map((value) => value.trim().toUpperCase()).filter(Boolean)
    } else if (detail.type === 4) {
      const normalizedAnswer = answer.toLowerCase()
      judgeAnswer.value = ['1', 'true'].includes(normalizedAnswer)
        ? 'true'
        : ['0', 'false'].includes(normalizedAnswer) ? 'false' : ''
    }
  } catch {
    questionVisible.value = false
    editingQuestionId.value = null
  } finally {
    questionLoading.value = false
  }
}

/** 保存题目：选项按 A、B、C、D 顺序读取，判断题不需要选项。 */
async function saveQuestion() {
  if (!questionFormRef.value) return
  await questionFormRef.value.validate()
  const isChoice = isChoiceType(questionForm.type)
  const options = isChoice ? optionLines.value : []
  if (isChoice && hasOptionGap.value) {
    ElMessage.warning('请按 A、B、C、D 顺序连续填写选项内容')
    return
  }
  if (isChoice && options.length < 2) {
    ElMessage.warning('选择题至少需要两个有效选项')
    return
  }

  let answer = ''
  if (isChoice) {
    const enteredAnswers = questionForm.type === 1
      ? (answerSingle.value ? [answerSingle.value] : [])
      : [...answerMultiple.value]
    const validLetters = new Set(options.map((_, index) => optionLetter(index)))
    if (!enteredAnswers.length) {
      ElMessage.warning('请选择正确答案')
      return
    }
    if (enteredAnswers.some((value) => !validLetters.has(value))) {
      ElMessage.warning(`答案须对应现有选项：${[...validLetters].join(', ')}`)
      return
    }
    answer = enteredAnswers.sort().join(',')
  } else if (questionForm.type === 4) {
    if (!judgeAnswer.value) {
      ElMessage.warning('请选择正确答案')
      return
    }
    answer = judgeAnswer.value === 'true' ? '1' : '0'
  } else {
    answer = questionForm.answer.trim()
  }
  if (!answer) {
    ElMessage.warning('请选择或填写正确答案')
    return
  }

  saving.value = true
  try {
    const form: QuestionForm = { ...questionForm, name: questionForm.name.trim(), options, answer }
    if (editingQuestionId.value) {
      await updateQuestion(editingQuestionId.value, form)
      ElMessage.success('题目已修改，并同步到引用它的考试')
    } else {
      await createQuestion(form)
      ElMessage.success('题目已添加')
    }
    questionVisible.value = false
    editingQuestionId.value = null
    await refreshQuestionBank()
  } finally {
    saving.value = false
  }
}

/** 创建考试或保存现有试卷的题目组成与考试时长。 */
async function saveExam() {
  if (!selectedIds.value.length) {
    ElMessage.warning('请至少选择一道题目')
    return
  }
  if (!examForm.name.trim()) {
    ElMessage.warning('请输入考试名称')
    return
  }
  saving.value = true
  try {
    const form = {
      name: examForm.name.trim(),
      duration: examForm.duration,
      questionIds: selectedIds.value,
    }
    if (existingExam.value) {
      await updateExam(String(existingExam.value.id), form)
      ElMessage.success('考试内容和时长已更新')
    } else {
      await createExam({
        courseId: courseId.value,
        sectionId: sectionId.value,
        ...form,
        type: examForm.type,
      })
      ElMessage.success('考试已创建')
    }
    router.push(`/admin/courses/${courseId.value}`)
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="flex w-full min-w-0 flex-col gap-8" v-loading="loading">
    <button type="button" class="-mb-3 flex w-fit items-center gap-1.5 text-sm text-ink-2 transition-colors hover:text-ink" @click="router.push(`/admin/courses/${courseId}`)">
      <ArrowLeft :size="16" :stroke-width="1.8" />
      返回课程
    </button>

    <PageHeader :title="existingExam ? '编辑考试' : '考试题目'" :description="existingExam ? '调整本次考试的题目内容和限时。' : '从题库选择题目组卷；新增的题目会保存到企业题库，可在其它考试中复用。'">
      <template #actions>
        <el-button :icon="Plus" @click="openQuestion">新建题目</el-button>
      </template>
    </PageHeader>

    <div class="grid min-w-0 grid-cols-1 gap-6 xl:grid-cols-[minmax(0,1.5fr)_minmax(18rem,1fr)]">
      <SurfacePanel class="min-w-0" :title="`题库`" :description="`共 ${total} 道题，已选 ${selectedIds.length} 道`">
        <el-checkbox-group v-if="availableQuestions.length" v-model="selectedIds" class="flex w-full min-w-0 flex-col gap-2">
          <div v-for="item in availableQuestions" :key="item.id" class="exam-question-row">
            <el-checkbox
              :value="String(item.id)"
              :aria-label="`选择题目：${item.name}`"
              class="exam-question-checkbox"
            >
              <span class="exam-question-copy">
                <span class="exam-question-title">{{ item.name }}</span>
                <span class="exam-question-meta">
                  <StatusBadge tone="neutral">{{ typeLabel(item.type) }}</StatusBadge>
                  <span class="tabular-nums">{{ item.score }} 分</span>
                </span>
              </span>
            </el-checkbox>
            <el-button
              v-if="bankQuestionIds.has(String(item.id))"
              text
              size="small"
              :icon="Pencil"
              class="exam-question-edit"
              title="修改题目"
              aria-label="修改题目"
              @click.stop="openEditQuestion(item)"
            >
              <span class="max-sm:hidden">编辑</span>
            </el-button>
          </div>
        </el-checkbox-group>
        <EmptyState v-else title="题库还没有题目" description="先新建一道题目，再选择组卷。">
          <template #action>
            <el-button type="primary" :icon="Plus" @click="openQuestion">新建题目</el-button>
          </template>
        </EmptyState>
        <div v-if="missingQuestionIds.length" class="mt-4 rounded-[12px] border border-caution/30 bg-caution-soft p-4">
          <p class="text-sm font-medium text-caution">有题目已不在当前题库中，请取消选中后再保存：</p>
          <div class="mt-2 flex flex-wrap gap-2">
            <el-tag v-for="id in missingQuestionIds" :key="id" closable @close="removeMissingQuestion(id)">
              已删除题目 {{ id }}
            </el-tag>
          </div>
        </div>
      </SurfacePanel>

      <SurfacePanel class="min-w-0" title="组卷" :description="existingExam ? '修改本次试卷内容与限时' : '填写考试信息并保存'">
        <el-form label-position="top">
          <el-form-item label="考试名称">
            <el-input v-model="examForm.name" placeholder="例如：课后测验" />
          </el-form-item>
          <el-form-item v-if="!existingExam" label="考试类型">
            <el-radio-group v-model="examForm.type">
              <el-radio-button :value="1">练习</el-radio-button>
              <el-radio-button :value="2">考试</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item v-else label="考试类型">
            <span class="text-sm text-ink-2">{{ examForm.type === 2 ? '正式考试' : '练习' }}</span>
          </el-form-item>
          <el-form-item label="考试限时（秒，0 表示不限）">
            <el-input-number v-model="examForm.duration" :min="0" :step="60" :controls="false" class="!w-full" />
          </el-form-item>
        </el-form>
        <p class="mb-4 text-sm text-ink-2">已选 {{ selectedIds.length }} 道题，总分 {{ availableQuestions.filter((item) => selectedIds.includes(String(item.id))).reduce((sum, item) => sum + (item.score || 0), 0) }} 分。</p>
        <el-button type="primary" class="w-full" :icon="Save" :loading="saving" @click="saveExam">{{ existingExam ? '保存修改' : '创建考试' }}</el-button>
      </SurfacePanel>
    </div>

    <el-dialog
      v-model="questionVisible"
      :title="editingQuestionId ? '修改题目' : '新建题目'"
      width="min(560px, calc(100vw - 32px))"
      destroy-on-close
      v-loading="questionLoading"
    >
      <p v-if="editingQuestionId" class="mb-4 rounded-[10px] bg-caution-soft px-3 py-2 text-xs leading-relaxed text-caution">
        题目在本企业内复用，保存后会同步影响引用它的考试。
      </p>
      <el-form ref="questionFormRef" :model="questionForm" :rules="rules" label-position="top">
        <el-form-item label="题干" prop="name"><el-input v-model="questionForm.name" type="textarea" :rows="2" /></el-form-item>
        <div class="grid grid-cols-2 gap-x-4 max-sm:grid-cols-1">
          <el-form-item label="题型" prop="type">
            <el-select v-model="questionForm.type" class="w-full">
              <el-option v-for="item in typeOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="分值"><el-input-number v-model="questionForm.score" :min="1" :max="100" :controls="false" class="!w-full" /></el-form-item>
        </div>
        <el-form-item v-if="isChoiceType(questionForm.type)" label="选项内容">
          <div class="w-full space-y-2">
            <div v-for="(_, index) in optionContents" :key="index" class="grid grid-cols-[2.5rem_minmax(0,1fr)] items-center gap-2">
              <span class="flex h-9 items-center justify-center rounded-lg border border-divider bg-canvas text-sm font-medium text-ink-2">{{ optionLetter(index) }}</span>
              <el-input v-model="optionContents[index]" :placeholder="`输入选项 ${optionLetter(index)} 的内容`" />
            </div>
            <el-button text :icon="Plus" @click="addChoiceOption">添加选项</el-button>
            <p class="text-xs leading-relaxed text-ink-3">每个字母对应一项内容；可填写 A、B、C、D 等选项。</p>
          </div>
        </el-form-item>
        <el-form-item label="正确答案">
          <el-radio-group v-if="questionForm.type === 1" v-model="answerSingle" class="answer-option-group flex flex-col items-start gap-1">
            <template v-for="(line, index) in optionLines" :key="index">
              <el-radio v-if="line" :value="optionLetter(index)" class="!h-auto !whitespace-normal">{{ optionLabel(index, line) }}</el-radio>
            </template>
          </el-radio-group>
          <el-checkbox-group v-else-if="questionForm.type === 2 || questionForm.type === 3" v-model="answerMultiple" class="answer-option-group flex flex-col items-start gap-1">
            <template v-for="(line, index) in optionLines" :key="index">
              <el-checkbox v-if="line" :value="optionLetter(index)" class="!h-auto !whitespace-normal">{{ optionLabel(index, line) }}</el-checkbox>
            </template>
          </el-checkbox-group>
          <el-radio-group v-else-if="questionForm.type === 4" v-model="judgeAnswer">
            <el-radio value="true">正确</el-radio>
            <el-radio value="false">错误</el-radio>
          </el-radio-group>
          <el-input v-else v-model="questionForm.answer" type="textarea" :rows="2" placeholder="请输入参考答案" />
        </el-form-item>
        <el-form-item label="解析（选填）"><el-input v-model="questionForm.analysis" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="questionVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" :disabled="questionLoading" @click="saveQuestion">
          {{ editingQuestionId ? '保存修改' : '保存题目' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.exam-question-row {
  box-sizing: border-box;
  display: flex;
  width: 100%;
  min-width: 0;
  padding: 12px 16px;
  align-items: flex-start;
  border: 1px solid var(--color-divider);
  border-radius: 12px;
  transition: border-color var(--duration-fast) var(--ease-apple);
}

.exam-question-row:hover {
  border-color: var(--color-hairline);
}

.exam-question-checkbox {
  display: flex;
  width: auto;
  min-width: 0;
  height: auto;
  margin: 0;
  flex: 1 1 0%;
  align-items: flex-start;
  white-space: normal;
}

.exam-question-checkbox :deep(.el-checkbox__input) {
  flex: 0 0 auto;
  margin-top: 2px;
}

.exam-question-checkbox :deep(.el-checkbox__label) {
  display: block;
  min-width: 0;
  flex: 1 1 0%;
  padding-left: 12px;
  line-height: 1.5;
  white-space: normal;
}

.exam-question-edit {
  flex: 0 0 auto;
  margin-left: 8px;
}

.exam-question-copy,
.exam-question-title {
  display: block;
  width: 100%;
  min-width: 0;
  overflow-wrap: anywhere;
  color: var(--color-ink);
}

.exam-question-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-top: 4px;
  font-size: 12px;
  color: var(--color-ink-3);
}
</style>
