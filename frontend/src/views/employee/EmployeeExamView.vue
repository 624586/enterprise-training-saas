<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useLearningStore } from '../../stores/learning'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, CheckCircle2, RotateCcw, XCircle } from 'lucide-vue-next'
import { getExamBySection, submitExam } from '../../api/exam'
import type { ExamResult, ExamTake } from '../../api/types'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import StatusBadge from '../../components/ui/StatusBadge.vue'
import EmptyState from '../../components/ui/EmptyState.vue'
import LoadingState from '../../components/ui/LoadingState.vue'

const route = useRoute()
const learningStore = useLearningStore()
const router = useRouter()
const sectionId = computed(() => String(route.params.sectionId))
const lessonId = computed(() => (typeof route.query.lessonId === 'string' ? route.query.lessonId : ''))

const loading = ref(false)
const submitting = ref(false)
const exam = ref<ExamTake | null>(null)
const results = ref<ExamResult[] | null>(null)
const startedAt = ref(Date.now())
const elapsedSeconds = ref(0)
const confirming = ref(false)
let timerId: ReturnType<typeof setInterval> | undefined
let timeoutHandled = false

/** 单选、判断、主观题的答案。 */
const singleAnswers = reactive<Record<string, string>>({})
/** 多选题的答案。 */
const multiAnswers = reactive<Record<string, string[]>>({})

const letters = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'
const totalScore = computed(() => results.value?.reduce((sum, item) => sum + (item.score || 0), 0) || 0)
const passed = computed(() => {
  if (!exam.value || !results.value) return false
  return totalScore.value * 100 >= (exam.value.totalScore || 0) * 60
})
const answeredCount = computed(() => {
  if (!exam.value) return 0
  return exam.value.questions.filter((question) => {
    const id = String(question.id)
    if (question.type === 2 || question.type === 3) return (multiAnswers[id] || []).length > 0
    return Boolean(singleAnswers[id]?.trim())
  }).length
})
const unansweredCount = computed(() => Math.max(0, (exam.value?.questions.length || 0) - answeredCount.value))
const remainingSeconds = computed(() => {
  const duration = exam.value?.duration || 0
  return duration > 0 ? Math.max(0, duration - elapsedSeconds.value) : 0
})

function formatClock(seconds: number) {
  const safe = Math.max(0, Math.floor(seconds))
  const hours = Math.floor(safe / 3600)
  const minutes = Math.floor((safe % 3600) / 60)
  const remainder = safe % 60
  return hours > 0
    ? `${String(hours).padStart(2, '0')}:${String(minutes).padStart(2, '0')}:${String(remainder).padStart(2, '0')}`
    : `${String(minutes).padStart(2, '0')}:${String(remainder).padStart(2, '0')}`
}

function stopTimer() {
  if (timerId) clearInterval(timerId)
  timerId = undefined
}

function startTimer() {
  stopTimer()
  timeoutHandled = false
  if (!exam.value) return
  timerId = setInterval(() => {
    const elapsed = Math.floor((Date.now() - startedAt.value) / 1000)
    elapsedSeconds.value = exam.value?.duration ? Math.min(exam.value.duration, elapsed) : elapsed
    if (exam.value?.duration && remainingSeconds.value === 0 && !timeoutHandled && !results.value) {
      timeoutHandled = true
      stopTimer()
      void submit(true)
    }
  }, 1000)
}

function jumpToQuestion(id: string) {
  document.getElementById(`question-${id}`)?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

/** 选项字母，提交给后端的答案使用字母。 */
function letter(index: number) {
  return letters[index] || String(index + 1)
}

/** 清理历史选项中手动录入的序号，展示时统一只添加一次字母。 */
function optionText(option: string) {
  return option.replace(/^\s*[A-Za-z][.．、)]\s*/, '').trim()
}

/** 加载试卷。 */
async function load() {
  stopTimer()
  loading.value = true
  exam.value = null
  try {
    exam.value = await getExamBySection(sectionId.value)
    results.value = null
    startedAt.value = Date.now()
    elapsedSeconds.value = 0
    for (const key of Object.keys(singleAnswers)) delete singleAnswers[key]
    for (const key of Object.keys(multiAnswers)) delete multiAnswers[key]
    startTimer()
  } catch {
    exam.value = null
  } finally {
    loading.value = false
  }
}

/** 组装答案并提交。 */
async function submit(isTimeout = false) {
  if (!exam.value || results.value || submitting.value) return
  if (!isTimeout && unansweredCount.value > 0) {
    confirming.value = true
    try {
      await ElMessageBox.confirm(
        `还有 ${unansweredCount.value} 道题没有作答，仍要提交试卷吗？`,
        '确认交卷',
        { type: 'warning', confirmButtonText: '仍然交卷', cancelButtonText: '继续作答' },
      )
    } catch {
      confirming.value = false
      return
    }
    confirming.value = false
    // 确认期间计时器可能已到期并自动交卷；避免重复提交。
    if (results.value || submitting.value) return
  }
  submitting.value = true
  stopTimer()
  try {
    const details = exam.value.questions.map((question) => {
      let answer = ''
      if (question.type === 2 || question.type === 3) {
        answer = [...(multiAnswers[String(question.id)] || [])].sort().join(',')
      } else {
        answer = singleAnswers[String(question.id)] || ''
      }
      return { questionId: String(question.id), answer }
    })
    const elapsed = Math.floor((Date.now() - startedAt.value) / 1000)
    const duration = exam.value.duration > 0 ? Math.min(exam.value.duration, Math.max(elapsedSeconds.value, elapsed)) : Math.max(elapsedSeconds.value, elapsed)
    elapsedSeconds.value = duration
    results.value = await submitExam(String(exam.value.id), { duration, details })
    learningStore.markChanged()
    ElMessage.success(isTimeout ? '考试时间结束，答卷已自动提交' : '答卷已提交')
  } finally {
    submitting.value = false
  }
}

/** 返回学习页。 */
function backToCourse() {
  if (lessonId.value) {
    router.push(`/learn/courses/${lessonId.value}`)
    return
  }
  router.push('/learn/courses')
}

onMounted(load)
watch(sectionId, load)
onBeforeUnmount(stopTimer)
</script>

<template>
  <div class="flex flex-col gap-8" v-loading="loading">
    <button type="button" class="-mb-3 flex w-fit items-center gap-1.5 text-sm text-ink-2 transition-colors hover:text-ink" @click="backToCourse">
      <ArrowLeft :size="16" :stroke-width="1.8" />
      返回课程
    </button>

    <LoadingState v-if="loading && !exam" />

    <template v-else-if="exam">
      <PageHeader :title="exam.name" :description="`共 ${exam.questions.length} 题，总分 ${exam.totalScore} 分`">
        <template #actions>
          <StatusBadge v-if="!results && exam.duration > 0" :tone="remainingSeconds <= 60 ? 'danger' : 'neutral'">
            剩余 {{ formatClock(remainingSeconds) }}
          </StatusBadge>
          <StatusBadge v-if="results" :tone="passed ? 'positive' : 'danger'">
            {{ passed ? '已通过' : '未通过' }}
          </StatusBadge>
        </template>
      </PageHeader>

      <!-- 答题 -->
      <template v-if="!results">
        <SurfacePanel title="答题进度" :description="`已作答 ${answeredCount} / ${exam.questions.length} 题${confirming ? ' · 正在确认交卷' : ''}`">
          <div class="flex flex-wrap gap-2">
            <button
              v-for="(question, questionIndex) in exam.questions"
              :key="question.id"
              type="button"
              class="grid size-9 place-items-center rounded-lg border text-sm font-medium tabular-nums transition-colors focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-accent"
              :class="(question.type === 2 || question.type === 3 ? (multiAnswers[String(question.id)] || []).length > 0 : Boolean(singleAnswers[String(question.id)]?.trim())) ? 'border-accent bg-accent-soft text-accent' : 'border-divider text-ink-2 hover:border-ink-3'"
              :aria-label="`第 ${questionIndex + 1} 题${(question.type === 2 || question.type === 3 ? (multiAnswers[String(question.id)] || []).length > 0 : Boolean(singleAnswers[String(question.id)]?.trim())) ? '已作答' : '未作答'}`"
              @click="jumpToQuestion(String(question.id))"
            >{{ questionIndex + 1 }}</button>
          </div>
        </SurfacePanel>

        <div v-for="(question, questionIndex) in exam.questions" :id="`question-${question.id}`" :key="question.id" class="scroll-mt-24">
        <SurfacePanel :title="`第 ${questionIndex + 1} 题 · ${question.score} 分`">
          <p class="mb-4 text-[15px] leading-relaxed text-ink">{{ question.name }}</p>

          <el-radio-group v-if="question.type === 1 || question.type === 4" v-model="singleAnswers[String(question.id)]" class="answer-option-group flex flex-col items-start gap-2">
            <template v-if="question.type === 1">
              <el-radio v-for="(option, index) in question.options || []" :key="index" :value="letter(index)" class="!h-auto !whitespace-normal !py-1">
                {{ letter(index) }}. {{ optionText(option) }}
              </el-radio>
            </template>
            <template v-else>
              <el-radio value="true">正确</el-radio>
              <el-radio value="false">错误</el-radio>
            </template>
          </el-radio-group>

          <el-checkbox-group v-else-if="question.type === 2 || question.type === 3" v-model="multiAnswers[String(question.id)]" class="answer-option-group flex flex-col items-start gap-2">
            <el-checkbox v-for="(option, index) in question.options || []" :key="index" :value="letter(index)" class="!h-auto !whitespace-normal !py-1">
              {{ letter(index) }}. {{ optionText(option) }}
            </el-checkbox>
          </el-checkbox-group>

          <el-input v-else v-model="singleAnswers[String(question.id)]" type="textarea" :rows="3" placeholder="请输入作答内容" />
        </SurfacePanel>
        </div>

        <div class="flex justify-end">
          <el-button type="primary" size="large" :loading="submitting" :disabled="confirming" @click="submit(false)">提交试卷</el-button>
        </div>
      </template>

      <!-- 结果 -->
      <template v-else>
        <SurfacePanel>
          <div class="flex flex-wrap items-center gap-x-12 gap-y-6">
            <div>
              <p class="text-[13px] text-ink-2">得分</p>
              <p class="mt-1.5 text-[34px] font-semibold tabular-nums" :class="passed ? 'text-positive' : 'text-danger'">{{ totalScore }}</p>
            </div>
            <div>
              <p class="text-[13px] text-ink-2">总分</p>
              <p class="mt-1.5 text-[20px] font-semibold tabular-nums text-ink">{{ exam.totalScore }}</p>
            </div>
            <div>
              <p class="text-[13px] text-ink-2">结果</p>
              <div class="mt-1.5"><StatusBadge :tone="passed ? 'positive' : 'danger'">{{ passed ? '已通过' : '未通过' }}</StatusBadge></div>
            </div>
          </div>
        </SurfacePanel>

        <SurfacePanel v-for="(item, index) in results" :key="item.questionId" :title="`第 ${index + 1} 题 · 得 ${item.score} 分`">
          <div class="flex items-start gap-3">
            <span class="mt-0.5 shrink-0" :class="item.correct ? 'text-positive' : 'text-danger'">
              <CheckCircle2 v-if="item.correct" :size="18" :stroke-width="2" />
              <XCircle v-else :size="18" :stroke-width="2" />
            </span>
            <div class="min-w-0 flex-1">
              <p class="text-[15px] text-ink">{{ item.name }}</p>
              <p class="mt-2 text-sm text-ink-2">你的答案：<span class="text-ink">{{ item.userAnswer || '未作答' }}</span></p>
              <p class="mt-1 text-sm text-ink-2">正确答案：<span class="text-ink">{{ item.correctAnswer }}</span></p>
              <p v-if="item.analysis" class="mt-2 rounded-[10px] bg-canvas px-3 py-2 text-sm leading-relaxed text-ink-2">{{ item.analysis }}</p>
            </div>
          </div>
        </SurfacePanel>

        <div class="flex justify-end gap-2">
          <el-button :icon="RotateCcw" @click="load">重新作答</el-button>
          <el-button @click="router.push('/learn/exam-records')">考试记录</el-button>
          <el-button type="primary" @click="backToCourse">返回课程</el-button>
        </div>
      </template>
    </template>

    <SurfacePanel v-else>
      <EmptyState title="没有找到该考试" description="请返回课程重新进入。" />
    </SurfacePanel>
  </div>
</template>
