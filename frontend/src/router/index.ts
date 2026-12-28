import { createRouter, createWebHistory, type RouteLocationNormalized, type RouteLocationRaw } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { useTenantStore } from '../stores/tenant'
import { TOKEN_KEY } from '../utils/session'

/** 平台运营人员的首页。 */
const PLATFORM_HOME = '/ops/dashboard'
/** 没有任何企业的用户允许访问的企业管理页路由名。 */
const TENANT_PAGE_ROUTE = 'tenants'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    // ---------- 公开页面 ----------
    { path: '/login', name: 'login', component: () => import('../views/LoginView.vue'), meta: { public: true } },
    { path: '/register', name: 'register', component: () => import('../views/RegisterView.vue'), meta: { public: true } },
    { path: '/register/enterprise', name: 'register-enterprise', component: () => import('../views/RegisterEnterpriseView.vue'), meta: { public: true } },
    { path: '/register/employee', name: 'register-employee', component: () => import('../views/RegisterEmployeeView.vue'), meta: { public: true } },

    // ---------- 平台运营端（meta.platform 只允许平台角色访问） ----------
    {
      path: '/ops',
      component: () => import('../layouts/PlatformLayout.vue'),
      redirect: '/ops/dashboard',
      meta: { platform: true },
      children: [
        { path: 'dashboard', name: 'platform-dashboard', component: () => import('../views/platform/PlatformDashboardView.vue'), meta: { title: '经营看板' } },
        { path: 'tenants', name: 'platform-tenants', component: () => import('../views/platform/PlatformTenantView.vue'), meta: { title: '企业运营' } },
        { path: 'exchange-codes', name: 'platform-exchange-codes', component: () => import('../views/platform/PlatformExchangeCodeView.vue'), meta: { title: '兑换码', platformAdminOnly: true } },
        { path: 'dictionaries', redirect: '/ops/dashboard' },
        { path: 'applications', name: 'platform-applications', component: () => import('../views/platform/PlatformApplicationView.vue'), meta: { title: '入驻审核', platformAdminOnly: true } },
        { path: 'invoices', name: 'platform-invoices', component: () => import('../views/platform/PlatformInvoiceView.vue'), meta: { title: '发票管理', platformAdminOnly: true } },
        { path: 'audit-logs', name: 'platform-audit-logs', component: () => import('../views/platform/PlatformAuditLogView.vue'), meta: { title: '操作审计', platformAdminOnly: true } },
        { path: 'operators', name: 'platform-operators', component: () => import('../views/platform/PlatformOperatorView.vue'), meta: { title: '平台账号', platformAdminOnly: true } },
      ],
    },

    // ---------- 企业管理端（meta.realm = admin） ----------
    {
      path: '/admin',
      component: () => import('../layouts/AdminLayout.vue'),
      redirect: '/admin/dashboard',
      meta: { realm: 'admin' },
      children: [
        { path: 'dashboard', name: 'admin-dashboard', component: () => import('../views/DashboardView.vue'), meta: { title: '概览' } },
        { path: 'tenants', name: TENANT_PAGE_ROUTE, component: () => import('../views/TenantManageView.vue'), meta: { title: '企业' } },
        { path: 'departments', name: 'departments', component: () => import('../views/org/DepartmentView.vue'), meta: { title: '部门' } },
        { path: 'employees', name: 'employees', component: () => import('../views/org/EmployeeView.vue'), meta: { title: '员工' } },
        { path: 'courses', name: 'courses', component: () => import('../views/course/CourseListView.vue'), meta: { title: '课程' } },
        { path: 'courses/:id', name: 'course-detail', component: () => import('../views/course/CourseDetailView.vue'), meta: { title: '课程编排' } },
        { path: 'courses/:id/exams/:sectionId', name: 'exam-authoring', component: () => import('../views/exam/ExamAuthoringView.vue'), meta: { title: '考试题目' } },
        { path: 'push', name: 'push', component: () => import('../views/push/PushCenterView.vue'), meta: { title: '推送' } },
        { path: 'reports', name: 'reports', component: () => import('../views/ReportsView.vue'), meta: { title: '学习报表' } },
        { path: 'messages', name: 'messages', component: () => import('../views/messages/MessageManageView.vue'), meta: { title: '公告与提醒' } },
        { path: 'billing', name: 'billing', component: () => import('../views/billing/BillingView.vue'), meta: { title: '订阅与席位' } },
      ],
    },

    // ---------- 员工学习端（meta.realm = employee） ----------
    {
      path: '/learn',
      component: () => import('../layouts/EmployeeLayout.vue'),
      redirect: '/learn/home',
      meta: { realm: 'employee' },
      children: [
        { path: 'home', name: 'employee-home', component: () => import('../views/employee/EmployeeHomeView.vue'), meta: { title: '学习首页' } },
        { path: 'courses', name: 'employee-courses', component: () => import('../views/employee/EmployeeCoursesView.vue'), meta: { title: '我的课程' } },
        { path: 'courses/:lessonId', name: 'employee-study', component: () => import('../views/employee/EmployeeStudyView.vue'), meta: { title: '学习课程' } },
        { path: 'exams/:sectionId', name: 'employee-exam', component: () => import('../views/employee/EmployeeExamView.vue'), meta: { title: '在线考试' } },
        { path: 'exam-records', name: 'employee-exam-records', component: () => import('../views/employee/EmployeeExamRecordsView.vue'), meta: { title: '考试记录' } },
        { path: 'messages', name: 'employee-messages', component: () => import('../views/employee/EmployeeMessagesView.vue'), meta: { title: '消息中心' } },
        { path: 'growth', name: 'employee-growth', component: () => import('../views/employee/EmployeeGrowthView.vue'), meta: { title: '我的成长' } },
      ],
    },

    { path: '/', redirect: '/login' },
    { path: '/:pathMatch(.*)*', redirect: '/login' },
  ],
})

/**
 * 路由守卫：按固定顺序执行下面的各步，前一步返回跳转目标时后续步骤不再执行。
 * 顺序不可调换：先确认登录，再加载身份，再确定企业，最后做权限与区域校验。
 */
router.beforeEach(async (to) => {
  // 第一步：未登录只允许访问公开页面，其他页面跳转登录并记住目标地址
  const token = localStorage.getItem(TOKEN_KEY)
  if (!token) {
    if (to.meta.public) {
      return true
    }
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  // 第二步：身份信息不是本次加载后刷新的，就向服务端拉取；失败说明登录已失效
  const authStore = useAuthStore()
  const tenantStore = useTenantStore()
  const refreshed = await ensureFreshContext(authStore)
  if (!refreshed) {
    return { name: 'login' }
  }

  // 第三步：当前企业无效或未选择时，回退到默认企业（或第一个可用企业）
  ensureValidActiveTenant(authStore, tenantStore)

  // 第四步：已登录用户访问登录、注册页时，直接跳到应进入的首页
  if (to.meta.public) {
    return authStore.isPlatformOperator ? PLATFORM_HOME : tenantStore.homePath
  }

  // 第五步：平台端页面只允许平台角色访问；超级管理员专属页面需要 PLATFORM_ADMIN
  if (to.meta.platform) {
    return checkPlatformAccess(to, authStore, tenantStore)
  }

  // 第六步：没有任何企业的用户只能进入企业管理页；平台运营人员回到平台首页
  if (!authStore.tenants.length) {
    return checkOnboardingAccess(to, authStore)
  }

  // 第七步：企业端页面要求当前企业的区域与页面声明的区域一致，否则回到该企业的首页
  return checkRealmAccess(to, tenantStore)
})

/** 第二步：必要时从服务端刷新身份。返回 false 表示刷新失败（登录已失效）。 */
async function ensureFreshContext(authStore: ReturnType<typeof useAuthStore>): Promise<boolean> {
  if (authStore.contextFresh) {
    return true
  }
  try {
    await authStore.refreshContext()
    return true
  } catch {
    return false
  }
}

/** 第三步：当前企业不在用户可访问列表中时，改选默认企业。 */
function ensureValidActiveTenant(
  authStore: ReturnType<typeof useAuthStore>,
  tenantStore: ReturnType<typeof useTenantStore>,
) {
  const hasValidTenant = Boolean(tenantStore.activeTenantId) && Boolean(tenantStore.accessFor(tenantStore.activeTenantId))
  if (hasValidTenant) {
    return
  }
  const preferred = authStore.defaultTenantId || authStore.tenants[0]?.tenantId || ''
  tenantStore.setActiveTenant(String(preferred))
}

/** 第五步：平台端访问控制。 */
function checkPlatformAccess(
  to: RouteLocationNormalized,
  authStore: ReturnType<typeof useAuthStore>,
  tenantStore: ReturnType<typeof useTenantStore>,
): RouteLocationRaw | true {
  if (!authStore.isPlatformOperator) {
    // 普通用户没有平台权限：有企业则去企业首页，没有则去企业管理页
    return authStore.tenants.length ? tenantStore.homePath : { name: TENANT_PAGE_ROUTE }
  }
  if (to.meta.platformAdminOnly && !authStore.isPlatformAdmin) {
    return PLATFORM_HOME
  }
  return true
}

/** 第六步：无企业用户的访问控制。 */
function checkOnboardingAccess(to: RouteLocationNormalized, authStore: ReturnType<typeof useAuthStore>): RouteLocationRaw | true {
  if (to.name === TENANT_PAGE_ROUTE) {
    return true
  }
  return authStore.isPlatformOperator ? PLATFORM_HOME : { name: TENANT_PAGE_ROUTE }
}

/** 第七步：企业端区域校验。 */
function checkRealmAccess(to: RouteLocationNormalized, tenantStore: ReturnType<typeof useTenantStore>): RouteLocationRaw | true {
  const requiredRealm = to.meta.realm as string | undefined
  const actualRealm = tenantStore.currentAccess?.realm
  const isRealmMismatch = requiredRealm !== undefined && requiredRealm !== actualRealm
  return isRealmMismatch ? tenantStore.homePath : true
}

export default router
