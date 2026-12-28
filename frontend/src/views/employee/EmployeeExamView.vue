<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useLearningStore } from '../../stores/learning'
import { ElMessage } from 'element-plus'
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
  loading.value = true
  try {
    exam.value = await getExamBySection(sectionId.value)
    results.value = null
    startedAt.value = Date.now()
    for (const key of Object.keys(singleAnswers)) delete singleAnswers[key]
    for (const key of Object.keys(multiAnswers)) delete multiAnswers[key]
  } finally {
    loading.value = false
  }
}

/** 组装答案并提交。 */
async function submit() {
  if (!exam.value) return
  submitting.value = true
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
    const duration = Math.max(0, Math.round((Date.now() - startedAt.value) / 1000))
    results.value = await submitExam(String(exam.value.id), { duration, details })
    learningStore.markChanged()
    ElMessage.success('答卷已提交')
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
          <StatusBadge v-if="results" :tone="passed ? 'positive' : 'danger'">
            {{ passed ? '已通过' : '未通过' }}
          </StatusBadge>
        </template>
      </PageHeader>

      <!-- 答题 -->
      <template v-if="!results">
        <SurfacePanel v-for="(question, questionIndex) in exam.questions" :key="question.id" :title="`第 ${questionIndex + 1} 题 · ${question.score} 分`">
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

        <div class="flex justify-end">
          <el-button type="primary" size="large" :loading="submitting" @click="submit">提交试卷</el-button>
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
          <el-button type="primary" @click="backToCourse">返回课程</el-button>
        </div>
      </template>
    </template>

    <SurfacePanel v-else>
      <EmptyState title="没有找到该考试" description="请返回课程重新进入。" />
    </SurfacePanel>
  </div>
</template>
