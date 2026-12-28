<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { BarChart3, Blocks, Building2, Clock3, CreditCard, LayoutGrid, LogOut, Megaphone, Menu, MessageSquare, Network, Users } from 'lucide-vue-next'
import { useAuthStore } from '../stores/auth'
import { useTenantStore } from '../stores/tenant'
import { resolveMediaUrl } from '../api/media'

/** 企业管理端的首页、企业页与课程编排的路径前缀。 */
const ADMIN_HOME = '/admin/dashboard'
const ADMIN_TENANTS = '/admin/tenants'
const ADMIN_COURSES = '/admin/courses'
const EMPLOYEE_HOME = '/learn/home'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const tenantStore = useTenantStore()
/** 移动端导航抽屉是否展开。 */
const mobileOpen = ref(false)

/** 管理端左侧导航菜单。 */
const menuItems = [
  { path: ADMIN_HOME, label: '概览', icon: LayoutGrid },
  { path: ADMIN_TENANTS, label: '企业', icon: Building2 },
  { path: '/admin/departments', label: '部门', icon: Network },
  { path: '/admin/employees', label: '员工', icon: Users },
  { path: ADMIN_COURSES, label: '课程', icon: Blocks },
  { path: '/admin/push', label: '推送', icon: Megaphone },
  { path: '/admin/reports', label: '报表', icon: BarChart3 },
  { path: '/admin/messages', label: '公告与提醒', icon: MessageSquare },
  { path: '/admin/billing', label: '订阅', icon: CreditCard },
]

const pageTitle = computed(() => String(route.meta.title || '概览'))

/** 是否已有可用企业空间。 */
const hasTenant = computed(() => tenantStore.tenants.length > 0)

/** 点击导航后收起移动端抽屉，再跳转页面。没有企业空间时给出提示而不是静默失败。 */
function navigate(path: string) {
  mobileOpen.value = false
  if (!hasTenant.value && path !== ADMIN_TENANTS) {
    ElMessage.warning('入驻申请审核中，审核通过后即可使用该功能')
    return
  }
  router.push(path)
}

/**
 * 菜单高亮规则：路径完全相同时高亮；“课程”菜单同时覆盖课程编排的子路由。
 */
function isMenuActive(path: string) {
  if (route.path === path) {
    return true
  }
  return path === ADMIN_COURSES && route.path.startsWith(`${ADMIN_COURSES}/`)
}

/** 切换企业：按新企业的身份区域跳转。员工身份进学习首页，其他进管理概览。 */
function switchTenant(value: string) {
  tenantStore.setActiveTenant(value)
  const access = tenantStore.accessFor(value)
  ElMessage.success(`已切换到 ${access?.tenantName || '企业'}`)
  const isEmployeeTenant = access?.realm === 'employee'
  router.replace(isEmployeeTenant ? EMPLOYEE_HOME : ADMIN_HOME)
}

/** 退出登录：二次确认后吊销令牌，清空企业状态，回到登录页。 */
async function signOut() {
  await ElMessageBox.confirm('退出后需要重新登录，是否继续？', '退出登录', { type: 'warning' })
  await authStore.logout()
  tenantStore.reset()
  router.replace('/login')
}

/** 进入布局时加载当前用户可用的企业列表；失败时错误已由请求层提示，布局仍需可用。 */
onMounted(async () => {
  try {
    await tenantStore.loadTenants()
  } catch {
    // 忽略：请求层已给出提示
  }
})
</script>

<template>
  <div class="min-h-screen bg-canvas">
    <!-- 移动端遮罩：抽屉打开时点击空白处关闭 -->
    <div
      v-if="mobileOpen"
      class="fixed inset-0 z-20 bg-black/30 backdrop-blur-[2px] lg:hidden"
      @click="mobileOpen = false"
    />

    <aside
      class="fixed inset-y-0 left-0 z-30 flex w-[232px] flex-col bg-canvas px-4 py-6 transition-transform duration-[240ms] ease-[cubic-bezier(0.25,0.1,0.25,1)] lg:translate-x-0"
      :class="mobileOpen ? 'translate-x-0' : '-translate-x-full'"
    >
      <button type="button" class="flex items-center gap-3 rounded-xl px-2 py-1.5 text-left transition-colors hover:bg-black/[0.03]" @click="navigate(ADMIN_HOME)">
        <img v-if="tenantStore.currentTenant?.logo" :src="resolveMediaUrl(tenantStore.currentTenant.logo)" :alt="`${tenantStore.currentTenant.name} Logo`" class="size-8 shrink-0 rounded-[9px] bg-surface object-contain p-0.5" />
        <span v-else class="grid size-8 shrink-0 place-items-center rounded-[9px] bg-ink text-white">
          <LayoutGrid :size="16" :stroke-width="2" />
        </span>
        <span class="min-w-0">
          <b class="block truncate text-[15px] font-semibold tracking-[-0.01em] text-ink">{{ tenantStore.currentTenant?.name || '培训运营台' }}</b>
          <small class="block text-xs text-ink-3">企业学习管理</small>
        </span>
      </button>

      <div class="mt-7 px-2">
        <p class="mb-2 text-xs text-ink-3">当前企业</p>
        <el-select
          v-if="tenantStore.tenants.length"
          :model-value="tenantStore.activeTenantId"
          size="default"
          placeholder="选择企业"
          class="w-full"
          @update:model-value="switchTenant"
        >
          <el-option v-for="tenant in tenantStore.tenants" :key="tenant.id" :label="tenant.name" :value="String(tenant.id)" />
        </el-select>
        <button
          v-else
          type="button"
          class="h-9 w-full rounded-[10px] bg-surface text-left text-sm font-medium text-accent shadow-[inset_0_0_0_1px_var(--color-hairline)] transition-colors hover:bg-accent-soft"
          @click="navigate(ADMIN_TENANTS)"
        >
          创建或加入企业
        </button>
        <p v-if="tenantStore.currentTenant" class="mt-2 truncate text-xs text-ink-3">{{ tenantStore.currentTenant.code }}</p>
      </div>

      <nav class="mt-6 flex flex-col gap-0.5" aria-label="主导航">
        <button
          v-for="item in menuItems"
          :key="item.path"
          type="button"
          class="group flex h-9 items-center gap-3 rounded-[10px] px-3 text-left text-[14px] transition-colors duration-[160ms]"
          :class="[
            isMenuActive(item.path) ? 'bg-surface font-medium text-ink shadow-[0_1px_2px_rgba(0,0,0,0.04)]' : 'text-ink-2 hover:bg-black/[0.035] hover:text-ink',
            !hasTenant && item.path !== ADMIN_TENANTS ? 'cursor-not-allowed opacity-40 hover:bg-transparent hover:text-ink-2' : '',
          ]"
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
          <b class="block truncate text-[13px] font-medium text-ink">{{ authStore.userName || '管理员' }}</b>
          <small class="block text-xs text-ink-3">企业管理员</small>
        </span>
        <button
          type="button"
          title="退出登录"
          aria-label="退出登录"
          class="grid size-8 place-items-center rounded-full text-ink-3 transition-colors hover:bg-black/[0.05] hover:text-ink"
          @click="signOut"
        >
          <LogOut :size="16" :stroke-width="1.8" />
        </button>
      </div>
    </aside>

    <div class="min-h-screen lg:pl-[232px]">
      <!-- 移动端顶栏：仅在窄屏显示，承载菜单按钮与页面标题 -->
      <header class="sticky top-0 z-10 flex h-12 items-center gap-3 border-b border-divider bg-canvas/85 px-4 backdrop-blur-xl lg:hidden">
        <button type="button" aria-label="打开导航" class="grid size-8 place-items-center rounded-full text-ink-2 hover:bg-black/[0.05]" @click="mobileOpen = true">
          <Menu :size="18" :stroke-width="1.8" />
        </button>
        <span class="text-[15px] font-semibold text-ink">{{ pageTitle }}</span>
        <span class="ml-auto max-w-[42%] truncate text-xs text-ink-3">{{ tenantStore.currentTenant?.name || '' }}</span>
      </header>

      <main class="mx-auto w-full max-w-[1240px] px-6 pb-16 pt-10 max-md:px-4 max-md:pt-6">
        <div v-if="!hasTenant" class="mb-8 flex items-start gap-3 rounded-[14px] bg-caution-soft px-5 py-4">
          <Clock3 :size="18" :stroke-width="1.8" class="mt-0.5 shrink-0 text-caution" />
          <div>
            <p class="text-sm font-semibold text-ink">还没有企业空间</p>
            <p class="mt-1 text-sm leading-relaxed text-ink-2">企业管理员需等待平台审核；员工可使用企业邀请码加入。审核通过后，其余功能会自动可用。</p>
          </div>
        </div>
        <RouterView :key="`${route.fullPath}:${tenantStore.activeTenantId}`" />
      </main>
    </div>
  </div>
</template>
