<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useLearningStore } from '../../stores/learning'
import type Hls from 'hls.js'

import { ElMessage } from 'element-plus'
import { ArrowLeft, CheckCircle2, ClipboardCheck, PlayCircle } from 'lucide-vue-next'
import { getCourse } from '../../api/course'
import { getMediaPlayback, resolveMediaUrl } from '../../api/media'

import { getLesson, reportLearningRecord } from '../../api/learning'
import type { CourseDetail, Lesson, Section } from '../../api/types'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import StatusBadge from '../../components/ui/StatusBadge.vue'
import EmptyState from '../../components/ui/EmptyState.vue'
import LoadingState from '../../components/ui/LoadingState.vue'

const route = useRoute()
const learningStore = useLearningStore()
const router = useRouter()
const lessonId = computed(() => String(route.params.lessonId))
const loading = ref(false)
const lesson = ref<Lesson | null>(null)
const course = ref<CourseDetail | null>(null)
const currentSection = ref<Section | null>(null)
const videoRef = ref<HTMLVideoElement>()
const playbackMessage = ref('')
let hlsPlayer: Hls | undefined
let playbackLoadToken = 0

/** 上次上报时间，用于节流，避免 timeupdate 频繁请求。 */
let lastReportAt = 0
/** 已上报完成的小节，避免重复上报。 */
let finishedSectionId = ''
/** 当前小节已停留的秒数 */
const dwellSeconds = ref(0)
/** 停留计时器 */
let dwellTimer: number | undefined
/** 原生视频只有处于播放状态时才累计学习时间 */let videoIsPlaying = false
interface FlatSection {
  chapterName: string
  section: Section
}

/** 把所有章节的小节拍平，便于侧栏展示与切换。 */
const flatSections = computed<FlatSection[]>(() => {
  const result: FlatSection[] = []
  for (const chapter of course.value?.chapters || []) {
    for (const section of chapter.sections || []) {
      result.push({ chapterName: chapter.name, section })
    }
  }
  return result
})

const totalSections = computed(() => flatSections.value.length)
const learnedSections = computed(() => lesson.value?.learnedSections || 0)
const progressPercent = computed(() => totalSections.value ? Math.round((learnedSections.value / totalSections.value) * 100) : 0)

/** 完成本节所需的停留秒数：优先用视频实际时长，其次用小节配置时长。 */
const requiredSeconds = computed(() => {
  const actual = videoRef.value?.duration
  if (actual && Number.isFinite(actual) && actual > 0) return Math.floor(actual)
  return currentSection.value?.duration || 0
})
/** 距离可以标记完成还差多少秒 */
const remainingSeconds = computed(() => Math.max(0, requiredSeconds.value - dwellSeconds.value))
/** 停留时间是否已满足要求 */
const canFinish = computed(() => requiredSeconds.value <= 0 || dwellSeconds.value >= requiredSeconds.value)

/** 加载课表与课程内容。 */
async function load() {
  loading.value = true
  try {
    const lessonData = await getLesson(lessonId.value)
    lesson.value = lessonData
    course.value = await getCourse(String(lessonData.courseId))
    const preferred = flatSections.value.find((item) => String(item.section.id) === String(lessonData.latestSectionId))
    currentSection.value = preferred?.section || firstVideoSection() || flatSections.value[0]?.section || null
    startDwell()
  } finally {
    loading.value = false
  }
}

/** 当前视频地址的类型：直链文件、B 站页面、其它网页或为空。 */
const videoKind = computed<'file' | 'bilibili' | 'page' | 'empty'>(() => {
  const url = currentSection.value?.videoUrl
  if (!url) return 'empty'
  if (/\/mds\/media\/\d+\/playback(?:[?#]|$)/i.test(url)) return 'file'
  if (/\.(mp4|webm|ogg|ogv|mov|m3u8)(\?|#|$)/i.test(url)) return 'file'
  if (/bilibili\.com\/video\//i.test(url)) return 'bilibili'
  return 'page'
})

/** B 站页面地址转换为内嵌播放器地址。 */
const embedUrl = computed(() => {
  const url = currentSection.value?.videoUrl
  if (!url) return ''
  const match = url.match(/\/video\/(BV[a-zA-Z0-9]+)/i)
  if (!match) return url
  try {
    const parsed = new URL(url)
    const page = parsed.searchParams.get('p') || '1'
    const t = parsed.searchParams.get('t')
    const seconds = t ? Math.floor(Number(t)) : 0
    return `https://player.bilibili.com/player.html?bvid=${match[1]}&page=${page}&high_quality=1&danmaku=0&autoplay=0&as_wide=1${seconds ? `&t=${seconds}` : ''}`
  } catch {
    return url
  }
})

/** 切换小节后重新计时；文件视频只累计播放且页面可见的时间。 */
function startDwell() {
  window.clearInterval(dwellTimer)
  dwellSeconds.value = 0
  videoIsPlaying = false
  dwellTimer = window.setInterval(() => {
    const video = videoRef.value
    const activelyPlaying = videoKind.value !== 'file'
      || (videoIsPlaying && Boolean(video && !video.paused && !video.ended))
    if (document.visibilityState === 'visible' && activelyPlaying) {
      dwellSeconds.value++
    }
  }, 1000)
}

/** 视频实际开始播放后开始累计时间。 */
function onVideoPlaying() {
  videoIsPlaying = true
}

/** 暂停、缓冲或拖动进度时停止累计；保留已观看时间。 */
function stopVideoDwell() {
  videoIsPlaying = false
}

/** 清理上一小节的 HLS 请求和媒体缓冲。 */
function destroyHlsPlayer() {
  playbackLoadToken++
  hlsPlayer?.destroy()
  hlsPlayer = undefined
}

function playbackStatusText(status: string) {
  if (status === 'PROCESSING' || status === 'NOT_STARTED') return '视频正在转码和加密，请稍后重新打开本节。'
  if (status === 'FAILED') return '视频转码失败，请联系企业管理员检查媒体服务配置。'
  if (status === 'DISABLED') return '视频加密播放尚未启用，请联系平台管理员。'
  return '暂时无法获取视频播放地址，请稍后重试。'
}

/** 受控视频使用短期签名 HLS 地址；旧 MP4 和外部 HLS 链接继续按原地址播放。 */
async function attachVideo() {
  const loadToken = ++playbackLoadToken
  hlsPlayer?.destroy()
  hlsPlayer = undefined
  playbackMessage.value = ''
  if (videoRef.value) {
    videoRef.value.pause()
    videoRef.value.removeAttribute('src')
    videoRef.value.load()
  }
  await nextTick()

  const section = currentSection.value
  const video = videoRef.value
  if (!section || section.type !== 1 || videoKind.value !== 'file' || !video) return

  const rawUrl = section.videoUrl
  if (!rawUrl) return
  let sourceUrl = rawUrl
  const managedId = rawUrl.match(/\/mds\/media\/(\d+)\/playback(?:[?#]|$)/i)?.[1]
  if (managedId) {
    try {
      const playback = await getMediaPlayback(managedId)
      if (loadToken !== playbackLoadToken) return
      if (playback.status !== 'READY' || !playback.url) {
        playbackMessage.value = playbackStatusText(playback.status)
        return
      }
      sourceUrl = playback.url
    } catch {
      if (loadToken === playbackLoadToken) playbackMessage.value = '无法获取视频播放地址，请稍后重试。'
      return
    }
  }

  if (loadToken !== playbackLoadToken) return
  const resolvedUrl = resolveMediaUrl(sourceUrl)
  const isHls = /\.m3u8(?:[?#]|$)/i.test(resolvedUrl)
  if (isHls && video.canPlayType('application/vnd.apple.mpegurl')) {
    video.src = resolvedUrl
    return
  }
  if (isHls) {
    const HlsModule = await import('hls.js')
    if (loadToken !== playbackLoadToken) return
    const HlsPlayer = HlsModule.default
    if (HlsPlayer.isSupported()) {
      const player = new HlsPlayer({ enableWorker: true, lowLatencyMode: false })
      hlsPlayer = player
      player.on(HlsPlayer.Events.ERROR, (_event, data) => {
        if (!data.fatal || loadToken !== playbackLoadToken) return
        playbackMessage.value = '视频加载失败，请检查播放文件或稍后重试。'
        player.destroy()
        if (hlsPlayer === player) hlsPlayer = undefined
      })
      player.loadSource(resolvedUrl)
      player.attachMedia(video)
      return
    }
    playbackMessage.value = '当前浏览器不支持 HLS 视频播放。'
    return
  }
  video.src = resolvedUrl
}

/** 拖动进度结束后，若视频仍在播放则恢复累计。 */
function onVideoSeeked() {
  const video = videoRef.value
  videoIsPlaying = Boolean(video && !video.paused && !video.ended)
}

/** 在浏览器新窗口打开原始地址。 */

function openExternal() {
  const url = currentSection.value?.videoUrl
  if (url) window.open(url, '_blank', 'noopener')
}

/** 优先选中第一个视频小节。 */
function firstVideoSection(): Section | undefined {
  return flatSections.value.find((item) => item.section.type === 1)?.section
}

/** 切换小节；视频切换后从头播放。 */
function selectSection(section: Section) {
  if (String(currentSection.value?.id) === String(section.id)) return
  currentSection.value = section
  startDwell()
  lastReportAt = 0
}

/** 上报学习进度。 */
async function report(finished: boolean) {
  const section = currentSection.value
  if (!section || !lesson.value) return
  if (finished && finishedSectionId === String(section.id)) return
  const video = videoRef.value
  const moment = video ? Math.floor(video.currentTime || 0) : 0
  const duration = video && Number.isFinite(video.duration) ? Math.floor(video.duration) : (section.duration || 0)
  try {
    await reportLearningRecord({
      lessonId: lessonId.value,
      sectionId: String(section.id),
      moment,
      duration,
      finished,
    })
    if (finished) {
      finishedSectionId = String(section.id)
      learningStore.markChanged()
      ElMessage.success('本节已完成')
      lesson.value = await getLesson(lessonId.value)
    }
  } catch {
    // 请求层已提示错误，避免打断播放
  }
}

/** 播放中每 15 秒上报一次进度。 */
function onTimeUpdate() {
  const video = videoRef.value
  // 观看进度达到 95% 即视为看完，比依赖 ended 事件更可靠
  if (video && video.duration > 0 && video.currentTime / video.duration >= 0.95 && canFinish.value) {
    report(true)
    return
  }
  const now = Date.now()
  if (now - lastReportAt < 15000) return
  lastReportAt = now
  report(false)
}
/** 视频播放结束后标记完成。 */
function onEnded() {  videoIsPlaying = false  report(true)
}

watch(
  () => `${currentSection.value?.id || ''}:${currentSection.value?.videoUrl || ''}`,
  () => { void attachVideo() },
  { flush: 'post' },
)

onUnmounted(() => {
  window.clearInterval(dwellTimer)
  destroyHlsPlayer()
})

onMounted(load)
</script>

<template>
  <div class="flex flex-col gap-8" v-loading="loading">
    <button type="button" class="-mb-3 flex w-fit items-center gap-1.5 text-sm text-ink-2 transition-colors hover:text-ink" @click="router.push('/learn/courses')">
      <ArrowLeft :size="16" :stroke-width="1.8" />
      返回我的课程
    </button>

    <LoadingState v-if="loading && !course" />

    <template v-else-if="lesson && course">
      <PageHeader :title="course.name" :description="`已完成 ${learnedSections} / ${totalSections} 个小节`">
        <template #actions>
          <StatusBadge :tone="lesson.status === 2 ? 'positive' : 'accent'">
            {{ lesson.status === 2 ? '已完成' : '学习中' }}
          </StatusBadge>
        </template>
      </PageHeader>

      <div class="h-1 overflow-hidden rounded-full bg-divider">
        <div class="h-full rounded-full bg-accent transition-[width] duration-[240ms]" :style="{ width: `${progressPercent}%` }" />
      </div>

      <div class="grid gap-6 lg:grid-cols-[280px_1fr]">
        <SurfacePanel title="课程目录">
          <div class="flex flex-col gap-4">
            <div v-for="chapter in course.chapters" :key="chapter.id">
              <p class="mb-2 text-[13px] font-medium text-ink-2">{{ chapter.name }}</p>
              <button
                v-for="section in chapter.sections"
                :key="section.id"
                type="button"
                class="mb-1 flex w-full items-center gap-2.5 rounded-[10px] px-3 py-2 text-left text-sm transition-colors"
                :class="String(currentSection?.id) === String(section.id) ? 'bg-accent-soft font-medium text-accent' : 'text-ink-2 hover:bg-canvas hover:text-ink'"
                @click="selectSection(section)"
              >
                <PlayCircle v-if="section.type === 1" :size="15" :stroke-width="1.8" class="shrink-0" />
                <ClipboardCheck v-else :size="15" :stroke-width="1.8" class="shrink-0" />
                <span class="truncate">{{ section.name }}</span>
              </button>
            </div>
          </div>
        </SurfacePanel>

        <SurfacePanel v-if="currentSection" :title="currentSection.name">
          <template v-if="currentSection.type === 1">
            <p v-if="playbackMessage" class="mb-3 rounded-[10px] bg-canvas px-4 py-3 text-sm text-ink-2">{{ playbackMessage }}</p>

            <video
              v-if="videoKind === 'file'"
              ref="videoRef"
              class="aspect-video w-full rounded-[12px] bg-black"
              controls
              @playing="onVideoPlaying"
              @pause="stopVideoDwell"
              @waiting="stopVideoDwell"
              @stalled="stopVideoDwell"
              @seeking="stopVideoDwell"
              @seeked="onVideoSeeked"
              @timeupdate="onTimeUpdate"
              @ended="onEnded"
            />
            <div v-else-if="videoKind === 'bilibili'" class="aspect-video w-full overflow-hidden rounded-[12px] bg-black">
              <iframe :src="embedUrl" class="h-full w-full" frameborder="0" allowfullscreen />
            </div>
            <div v-else-if="videoKind === 'page'" class="flex flex-col items-center justify-center rounded-[12px] bg-canvas px-6 py-16 text-center">
              <p class="text-[15px] font-semibold text-ink">该链接是网页地址，无法内嵌播放</p>
              <p class="mt-2 max-w-sm text-sm leading-relaxed text-ink-2">可以点击下方按钮在新窗口打开，或请管理员改用 mp4 直链 / B 站视频地址。</p>
              <el-button type="primary" class="mt-5" @click="openExternal">在新窗口打开</el-button>
            </div>
            <EmptyState v-else title="该小节还没有视频" description="请联系企业管理员补充视频地址。" />
            <div class="mt-4 flex flex-wrap items-center justify-end gap-3">
              <span v-if="!canFinish" class="text-xs tabular-nums text-ink-3">
                还需停留 {{ Math.floor(remainingSeconds / 60) }} 分 {{ remainingSeconds % 60 }} 秒
              </span>
              <el-button :icon="CheckCircle2" :disabled="!canFinish" @click="report(true)">我已学完本节</el-button>
            </div>
          </template>
          <template v-else>
            <div class="flex flex-col items-center justify-center px-6 py-16 text-center">
              <span class="grid size-12 place-items-center rounded-full bg-accent-soft text-accent">
                <ClipboardCheck :size="22" :stroke-width="1.8" />
              </span>
              <p class="mt-4 text-[17px] font-semibold text-ink">这是一个考试小节</p>
              <p class="mt-2 max-w-sm text-sm leading-relaxed text-ink-2">完成考试后，成绩会自动记录到学习进度；正式考试通过还会签发证书。</p>
              <el-button type="primary" class="mt-6" @click="router.push(`/learn/exams/${currentSection.id}?lessonId=${lessonId}`)">开始考试</el-button>
            </div>
          </template>
        </SurfacePanel>

        <SurfacePanel v-else>
          <EmptyState title="课程还没有内容" description="请联系企业管理员编排课程小节。" />
        </SurfacePanel>
      </div>
    </template>

    <SurfacePanel v-else>
      <EmptyState title="没有找到该学习任务" description="可能已被撤回或移出企业。">
        <template #action>
          <el-button @click="router.push('/learn/courses')">返回我的课程</el-button>
        </template>
      </EmptyState>
    </SurfacePanel>
  </div>
</template>
