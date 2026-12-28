<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { Building2, ClipboardCheck, ClipboardList, FileText, LayoutDashboard, LogOut, Menu, Ticket, UsersRound } from 'lucide-vue-next'
import { useAuthStore } from '../stores/auth'

/** 平台运营端首页与登录页。 */
const PLATFORM_HOME = '/ops/dashboard'
const LOGIN_PATH = '/login'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
/** 移动端导航抽屉是否展开。 */
const mobileOpen = ref(false)

/**
 * 平台菜单。标记 adminOnly 的入口只对平台超级管理员展示，平台运营人员看不到。
 * 过滤在组件创建时执行一次，与原实现保持一致。
 */
const menuItems = [
  { path: PLATFORM_HOME, label: '经营看板', icon: LayoutDashboard },
  { path: '/ops/tenants', label: '企业运营', icon: Building2 },
  { path: '/ops/exchange-codes', label: '兑换码', icon: Ticket, adminOnly: true },
  { path: '/ops/applications', label: '入驻审核', icon: ClipboardCheck, adminOnly: true },
  { path: '/ops/invoices', label: '发票管理', icon: FileText, adminOnly: true },
  { path: '/ops/audit-logs', label: '操作审计', icon: ClipboardList, adminOnly: true },
  { path: '/ops/operators', label: '平台账号', icon: UsersRound, adminOnly: true },
].filter((item) => !item.adminOnly || authStore.isPlatformAdmin)

const pageTitle = computed(() => String(route.meta.title || '平台运营'))
const roleLabel = computed(() => (authStore.platformRole === 'PLATFORM_ADMIN' ? '平台超级管理员' : '平台运营'))

/** 点击导航后收起移动端抽屉，再跳转页面。 */
function navigate(path: string) {
  mobileOpen.value = false
  router.push(path)
}

/** 菜单高亮：当前路由以菜单路径开头即高亮。 */
function isMenuActive(path: string) {
  return route.path.startsWith(path)
}

/** 退出平台工作台：二次确认后吊销令牌，回到登录页。 */
async function signOut() {
  await ElMessageBox.confirm('退出平台运营工作台？', '退出登录', { type: 'warning' })
  await authStore.logout()
  router.replace(LOGIN_PATH)
}
</script>

<template>
  <div class="min-h-screen bg-canvas">
    <div v-if="mobileOpen" class="fixed inset-0 z-20 bg-black/30 backdrop-blur-[2px] lg:hidden" @click="mobileOpen = false" />

    <aside
      class="fixed inset-y-0 left-0 z-30 flex w-[232px] flex-col bg-canvas px-4 py-6 transition-transform duration-[240ms] ease-[cubic-bezier(0.25,0.1,0.25,1)] lg:translate-x-0"
      :class="mobileOpen ? 'translate-x-0' : '-translate-x-full'"
    >
      <button type="button" class="flex items-center gap-3 rounded-xl px-2 py-1.5 text-left transition-colors hover:bg-black/[0.03]" @click="navigate(PLATFORM_HOME)">
        <span class="grid size-8 place-items-center rounded-[9px] bg-ink text-white">
          <LayoutDashboard :size="16" :stroke-width="2" />
        </span>
        <span class="min-w-0">
          <b class="block text-[15px] font-semibold tracking-[-0.01em] text-ink">SaaS 运营台</b>
          <small class="block text-xs text-ink-3">Platform Operations</small>
        </span>
      </button>

      <div class="mt-7 rounded-[12px] bg-surface px-4 py-3">
        <p class="text-xs text-ink-3">当前工作域</p>
        <p class="mt-1 text-sm font-semibold text-ink">平台运营</p>
        <p class="text-xs text-ink-3">跨企业视角</p>
      </div>

      <nav class="mt-6 flex flex-col gap-0.5" aria-label="平台导航">
        <button
          v-for="item in menuItems"
          :key="item.path"
          type="button"
          class="group flex h-9 items-center gap-3 rounded-[10px] px-3 text-left text-[14px] transition-colors duration-[160ms]"
          :class="isMenuActive(item.path) ? 'bg-surface font-medium text-ink shadow-[0_1px_2px_rgba(0,0,0,0.04)]' : 'text-ink-2 hover:bg-black/[0.035] hover:text-ink'"
          @click="navigate(item.path)"
        >
          <component :is="item.icon" :size="17" :stroke-width="1.8" :class="isMenuActive(item.path) ? 'text-accent' : 'text-ink-3 group-hover:text-ink-2'" />
          <span>{{ item.label }}</span>
        </button>
      </nav>

      <div class="mt-auto flex items-center gap-3 border-t border-divider px-2 pt-4">
        <span class="grid size-8 shrink-0 place-items-center rounded-full bg-accent-soft text-sm font-semibold text-accent">
          {{ (authStore.userName || '管').slice(0, 1) }}
        </span>
        <span class="min-w-0 flex-1">
          <b class="block truncate text-[13px] font-medium text-ink">{{ authStore.userName }}</b>
          <small class="block truncate text-xs text-ink-3">{{ roleLabel }}</small>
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
      </header>

      <main class="mx-auto w-full max-w-[1240px] px-6 pb-16 pt-10 max-md:px-4 max-md:pt-6">
        <RouterView />
      </main>
    </div>
  </div>
</template>
