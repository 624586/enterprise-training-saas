<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { Bell, CheckCheck, Search } from 'lucide-vue-next'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getMessage, getMessagePage, markAllMessagesRead, markMessageRead } from '../../api/messages'
import type { InboxMessage } from '../../api/types'
import { useMessagesStore } from '../../stores/messages'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import EmptyState from '../../components/ui/EmptyState.vue'
import LoadingState from '../../components/ui/LoadingState.vue'

const messagesStore = useMessagesStore()
const messages = ref<InboxMessage[]>([])
const selected = ref<InboxMessage | null>(null)
const drawerOpen = ref(false)
const loading = ref(false)
const total = ref(0)
const pageNo = ref(1)
const pageSize = 12
const type = ref<number | undefined>()
const readFlag = ref<number | undefined>()
const keyword = ref('')
const searchText = ref('')

function typeName(value: number) {
  return ({ 1: '系统通知', 2: '学习提醒', 3: '考试提醒', 4: '企业公告', 5: '推送通知' } as Record<number, string>)[value] || '通知'
}

async function load() {
  loading.value = true
  try {
    const result = await getMessagePage({
      pageNo: pageNo.value,
      pageSize,
      type: type.value,
      readFlag: readFlag.value,
      keyword: keyword.value || undefined,
    })
    messages.value = result.list || []
    total.value = result.total || 0
    await messagesStore.refreshUnreadCount()
  } catch {
    messages.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function applyFilters() {
  pageNo.value = 1
  keyword.value = searchText.value.trim()
  load()
}

async function openMessage(row: InboxMessage) {
  try {
    selected.value = await getMessage(String(row.id))
    drawerOpen.value = true
    if (selected.value.readFlag === 0) {
      await markMessageRead(String(row.id))
      selected.value.readFlag = 1
      const current = messages.value.find((item) => String(item.id) === String(row.id))
      if (current) current.readFlag = 1
      if (readFlag.value === 0) {
        await load()
      } else {
        await messagesStore.refreshUnreadCount()
      }
    }
  } catch {
    // 请求错误由统一拦截器提示。
  }
}

async function markAllRead() {
  if (!messagesStore.unreadCount) return
  try {
    await ElMessageBox.confirm('将当前企业的全部消息标记为已读？', '全部标为已读', { type: 'info', confirmButtonText: '确认' })
    await markAllMessagesRead()
    messages.value.forEach((item) => { item.readFlag = 1 })
    if (selected.value) selected.value.readFlag = 1
    messagesStore.setUnreadCount(0)
    ElMessage.success('全部消息已标为已读')
    await load()
  } catch {
    // 用户取消时不做处理；请求失败会由统一拦截器提示。
  }
}

watch([type, readFlag], () => {
  pageNo.value = 1
  load()
})
watch(pageNo, load)
onMounted(load)
</script>

<template>
  <div class="flex flex-col gap-8">
    <PageHeader title="消息中心" description="学习提醒、考试提醒、企业公告和系统通知会集中显示在这里。">
      <template #actions>
        <el-button :icon="CheckCheck" :disabled="messagesStore.unreadCount === 0" @click="markAllRead">全部标为已读</el-button>
      </template>
    </PageHeader>

    <SurfacePanel>
      <div class="mb-5 flex flex-wrap items-center justify-between gap-3">
        <div class="flex flex-wrap items-center gap-2">
          <el-select v-model="type" clearable placeholder="全部类型" class="!w-36" aria-label="消息类型">
            <el-option :value="1" label="系统通知" />
            <el-option :value="2" label="学习提醒" />
            <el-option :value="3" label="考试提醒" />
            <el-option :value="4" label="企业公告" />
            <el-option :value="5" label="推送通知" />
          </el-select>
          <el-select v-model="readFlag" clearable placeholder="全部状态" class="!w-32" aria-label="阅读状态">
            <el-option :value="0" label="未读" />
            <el-option :value="1" label="已读" />
          </el-select>
        </div>
        <form class="flex w-full gap-2 sm:w-auto" @submit.prevent="applyFilters">
          <el-input v-model="searchText" clearable placeholder="搜索标题或内容" class="sm:!w-64" :prefix-icon="Search" @clear="applyFilters" />
          <el-button native-type="submit">搜索</el-button>
        </form>
      </div>

      <LoadingState v-if="loading && !messages.length" />
      <ul v-else-if="messages.length" class="divide-y divide-divider">
        <li v-for="message in messages" :key="message.id">
          <button type="button" class="flex min-h-[72px] w-full items-center gap-4 py-4 text-left" @click="openMessage(message)">
            <span class="grid size-9 shrink-0 place-items-center rounded-full bg-canvas text-ink-2">
              <span v-if="message.readFlag === 0" class="size-2 rounded-full bg-accent" aria-label="未读" />
              <Bell v-else :size="16" :stroke-width="1.7" />
            </span>
            <span class="min-w-0 flex-1">
              <span class="flex flex-wrap items-center gap-x-2 gap-y-1">
                <span class="truncate text-sm font-medium text-ink">{{ message.title }}</span>
                <span class="shrink-0 rounded border border-divider px-1.5 py-0.5 text-[11px] text-ink-2">{{ typeName(message.type) }}</span>
                <span v-if="message.readFlag === 0" class="shrink-0 text-xs font-medium text-accent">未读</span>
              </span>
              <span class="mt-1 block truncate text-sm text-ink-2">{{ message.content || '打开查看详情' }}</span>
            </span>
            <time class="shrink-0 text-xs tabular-nums text-ink-2 max-sm:hidden">{{ message.createTime || '—' }}</time>
          </button>
        </li>
      </ul>
      <EmptyState v-else title="暂无消息" description="收到新的培训提醒或企业公告后，会显示在这里。" />

      <div v-if="total" class="mt-5 flex flex-wrap items-center justify-between gap-3 border-t border-divider pt-4 text-xs text-ink-2">
        <span>共 {{ total }} 条 · 未读 {{ messagesStore.unreadCount }} 条</span>
        <el-pagination v-model:current-page="pageNo" :page-size="pageSize" :total="total" layout="prev, pager, next" background hide-on-single-page />
      </div>
    </SurfacePanel>

    <el-drawer v-model="drawerOpen" :title="selected?.title || '消息详情'" size="min(560px, 100vw)" destroy-on-close>
      <template v-if="selected">
        <div class="flex items-center justify-between gap-3 border-b border-divider pb-4">
          <span class="rounded border border-divider px-2 py-1 text-xs text-ink-2">{{ typeName(selected.type) }}</span>
          <time class="text-xs tabular-nums text-ink-2">{{ selected.createTime || '—' }}</time>
        </div>
        <p class="whitespace-pre-wrap break-words py-6 text-sm leading-7 text-ink">{{ selected.content || '暂无正文' }}</p>
        <p class="border-t border-divider pt-4 text-xs text-ink-2">{{ selected.readFlag === 1 ? '已读' : '未读' }}</p>
      </template>
    </el-drawer>
  </div>
</template>
