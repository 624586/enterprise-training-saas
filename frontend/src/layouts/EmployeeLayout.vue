<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Bell, BookOpen, ClipboardCheck, LayoutGrid, LogOut, Menu, TrendingUp } from 'lucide-vue-next'
import { useAuthStore } from '../stores/auth'
import { useTenantStore } from '../stores/tenant'
import { useMessagesStore } from '../stores/messages'
import { resolveMediaUrl } from '../api/media'

/** 员工学习端首页与企业管理端首页。 */
const EMPLOYEE_HOME = '/learn/home'
const ADMIN_HOME = '/admin/dashboard'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const tenantStore = useTenantStore()
const messagesStore = useMessagesStore()
/** 移动端导航抽屉是否展开。 */
const mobileOpen = ref(false)

/** 员工端左侧导航菜单。 */
const menuItems = [
  { path: EMPLOYEE_HOME, label: '学习首页', icon: LayoutGrid },
  { path: '/learn/courses', label: '我的课程', icon: BookOpen },
  { path: '/learn/exam-records', label: '考试记录', icon: ClipboardCheck },
  { path: '/learn/messages', label: '消息中心', icon: Bell },
  { path: '/learn/growth', label: '我的成长', icon: TrendingUp },
]

const pageTitle = computed(() => String(route.meta.title || '学习首页'))

/** 点击导航后收起移动端抽屉，再跳转页面。 */
function navigate(path: string) {
  mobileOpen.value = false
  router.push(path)
}

/** 切换企业：具备管理员身份的企业进入管理端，否则回到员工学习首页。 */
function switchTenant(value: string) {
  tenantStore.setActiveTenant(value)
  const access = tenantStore.accessFor(value)
  ElMessage.success(`已切换到 ${access?.tenantName || '企业'}`)
  const isAdminTenant = access?.realm === 'admin'
  router.replace(isAdminTenant ? ADMIN_HOME : EMPLOYEE_HOME)
}

/** 退出登录：二次确认后吊销令牌，清空企业状态，回到登录页。 */
async function signOut() {
  await ElMessageBox.confirm('退出后需要重新登录，是否继续？', '退出登录', { type: 'warning' })
  await authStore.logout()
  tenantStore.reset()
  router.replace('/login')
}

/** 进入布局时加载企业列表；失败时错误已由请求层提示，布局仍需可用。 */
onMounted(async () => {
  try {
    await tenantStore.loadTenants()
    await messagesStore.refreshUnreadCount()
  } catch {
    // 忽略：请求层已给出提示
  }
})

watch(() => tenantStore.activeTenantId, () => {
  messagesStore.setUnreadCount(0)
  messagesStore.refreshUnreadCount()
})
</script>

<template>
  <div class="min-h-screen bg-canvas">
    <div
      v-if="mobileOpen"
      class="fixed inset-0 z-20 bg-black/30 backdrop-blur-[2px] lg:hidden"
      @click="mobileOpen = false"
    />

    <aside
      class="fixed inset-y-0 left-0 z-30 flex w-[232px] flex-col bg-canvas px-4 py-6 transition-transform duration-[240ms] ease-[cubic-bezier(0.25,0.1,0.25,1)] lg:translate-x-0"
      :class="mobileOpen ? 'translate-x-0' : '-translate-x-full'"
    >
      <button type="button" class="flex items-center gap-3 rounded-xl px-2 py-1.5 text-left transition-colors hover:bg-black/[0.03]" @click="navigate(EMPLOYEE_HOME)">
        <img v-if="tenantStore.currentTenant?.logo" :src="resolveMediaUrl(tenantStore.currentTenant.logo)" :alt="`${tenantStore.currentTenant.name} Logo`" class="size-8 shrink-0 rounded-[9px] bg-surface object-contain p-0.5" />
        <span v-else class="grid size-8 shrink-0 place-items-center rounded-[9px] bg-ink text-white">
          <BookOpen :size="16" :stroke-width="2" />
        </span>
        <span class="min-w-0">
          <b class="block truncate text-[15px] font-semibold tracking-[-0.01em] text-ink">{{ tenantStore.currentTenant?.name || '培训运营台' }}</b>
          <small class="block text-xs text-ink-3">员工学习空间</small>
        </span>
      </button>

      <div class="mt-7 px-2">
        <p class="mb-2 text-xs text-ink-3">当前企业</p>
        <el-select v-if="tenantStore.tenants.length" :model-value="tenantStore.activeTenantId" size="default" class="w-full" @update:model-value="switchTenant">
          <el-option v-for="tenant in tenantStore.tenants" :key="tenant.id" :label="tenant.name" :value="String(tenant.id)" />
        </el-select>
        <p v-if="tenantStore.currentTenant" class="mt-2 truncate text-xs text-ink-3">{{ tenantStore.currentTenant.code }}</p>
      </div>

      <nav class="mt-6 flex flex-col gap-0.5" aria-label="员工导航">
        <button
          v-for="item in menuItems"
          :key="item.path"
          type="button"
          class="group flex h-9 items-center gap-3 rounded-[10px] px-3 text-left text-[14px] transition-colors duration-[160ms]"
          :class="route.path === item.path ? 'bg-surface font-medium text-ink shadow-[0_1px_2px_rgba(0,0,0,0.04)]' : 'text-ink-2 hover:bg-black/[0.035] hover:text-ink'"
          @click="navigate(item.path)"
        >
          <component :is="item.icon" :size="17" :stroke-width="1.8" :class="route.path === item.path ? 'text-accent' : 'text-ink-3 group-hover:text-ink-2'" />
          <span>{{ item.label }}</span>
          <el-badge v-if="item.path === '/learn/messages' && messagesStore.unreadCount" :value="messagesStore.unreadCount" :max="99" class="ml-auto" />
        </button>
      </nav>

      <div class="mt-auto flex items-center gap-3 border-t border-divider px-2 pt-4">
        <span class="grid size-8 shrink-0 place-items-center rounded-full bg-accent-soft text-sm font-semibold text-accent">
          {{ (authStore.userName || '员').slice(0, 1) }}
        </span>
        <span class="min-w-0 flex-1">
          <b class="block truncate text-[13px] font-medium text-ink">{{ authStore.userName || '员工' }}</b>
          <small class="block truncate text-xs text-ink-3">{{ tenantStore.currentAccess?.roleName || '学员' }}</small>
        </span>
        <button type="button" title="退出登录" aria-label="退出登录" class="grid size-8 place-items-center rounded-full text-ink-3 transition-colors hover:bg-black/[0.05] hover:text-ink" @click="signOut">
          <LogOut :size="16" :stroke-width="1.8" />
        </button>
      </div>
    </aside>

    <div class="min-h-screen lg:pl-[232px]">
      <header class="sticky top-0 z-10 flex h-12 items-center gap-3 border-b border-divider bg-canvas/85 px-4 backdrop-blur-xl lg:hidden">
        <button type="button" aria-label="打开导航" class="grid size-8 place-items-center rounded-full text-ink-2 hover:bg-black/[0.05]" @click="mobileOpen = true">
          <Menu :size="18" :stroke-width="1.8" />
        </button>
        <span class="text-[15px] font-semibold text-ink">{{ pageTitle }}</span>
        <span class="ml-auto max-w-[42%] truncate text-xs text-ink-3">{{ tenantStore.currentTenant?.name }}</span>
      </header>

      <main class="mx-auto w-full max-w-[1100px] px-6 pb-16 pt-10 max-md:px-4 max-md:pt-6">
        <RouterView :key="`${route.fullPath}:${tenantStore.activeTenantId}`" />
      </main>
    </div>
  </div>
</template>
