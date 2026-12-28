import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { getAccessContext, login as loginApi, logout as logoutApi } from '../api/auth'
import type { AccessContext, LoginResult, PlatformRole, Role, TenantAccess } from '../api/types'
import { ACCESS_CONTEXT_KEY, clearSession, TOKEN_KEY, USER_ID_KEY, USER_NAME_KEY } from '../utils/session'

/** 身份上下文中的“未登录”初始分区。 */
const REALM_ONBOARDING = 'onboarding'
const PLATFORM_ROLE_NONE: PlatformRole = 'NONE'
/** 角色编码中包含这些关键字时视为管理角色（与后端 AuthServiceImpl 的判断保持一致）。 */
const ADMIN_ROLE_KEYWORDS = ['admin', 'manager']

/** 从本地缓存读取上次保存的身份上下文；解析失败时视为无缓存。 */
function readStoredContext(): AccessContext | null {
  try {
    const raw = localStorage.getItem(ACCESS_CONTEXT_KEY)
    return raw ? JSON.parse(raw) as AccessContext : null
  } catch {
    return null
  }
}

export const useAuthStore = defineStore('auth', () => {
  const stored = readStoredContext()
  const token = ref(localStorage.getItem(TOKEN_KEY) || '')
  const userId = ref(stored?.userId || localStorage.getItem(USER_ID_KEY) || '')
  const userName = ref(stored?.name || localStorage.getItem(USER_NAME_KEY) || '')
  const defaultRealm = ref<AccessContext['defaultRealm']>(stored?.defaultRealm || REALM_ONBOARDING)
  const defaultTenantId = ref(stored?.defaultTenantId || '')
  const platformRole = ref<PlatformRole>(stored?.platformRole || PLATFORM_ROLE_NONE)
  const roles = ref<Role[]>(stored?.roles || [])
  const tenants = ref<TenantAccess[]>(stored?.tenants || [])
  /** 本次页面加载后是否已从服务端刷新过身份，路由守卫据此决定是否重新拉取。 */
  const contextFresh = ref(false)

  const isLoggedIn = computed(() => Boolean(token.value))
  const isAdmin = computed(() => roles.value.some((role) => isAdminRoleCode(role.code)))
  const isPlatformAdmin = computed(() => platformRole.value === 'PLATFORM_ADMIN')
  const isPlatformOperator = computed(() => platformRole.value !== PLATFORM_ROLE_NONE)

  /** 把服务端身份上下文写入内存与本地缓存。 */
  function saveContext(context: AccessContext) {
    userId.value = String(context.userId || '')
    userName.value = context.name || '用户'
    defaultRealm.value = context.defaultRealm || REALM_ONBOARDING
    defaultTenantId.value = context.defaultTenantId ? String(context.defaultTenantId) : ''
    platformRole.value = context.platformRole || PLATFORM_ROLE_NONE
    roles.value = context.roles || []
    tenants.value = context.tenants || []
    contextFresh.value = true

    localStorage.setItem(USER_ID_KEY, userId.value)
    localStorage.setItem(USER_NAME_KEY, userName.value)
    localStorage.setItem(ACCESS_CONTEXT_KEY, JSON.stringify({
      userId: userId.value,
      name: userName.value,
      defaultRealm: defaultRealm.value,
      defaultTenantId: defaultTenantId.value,
      platformRole: platformRole.value,
      roles: roles.value,
      tenants: tenants.value,
    }))
  }

  /** 登录成功后保存令牌与身份上下文。 */
  function persist(result: LoginResult) {
    token.value = result.token
    localStorage.setItem(TOKEN_KEY, token.value)
    saveContext(result)
  }

  async function login(phone: string, password: string) {
    const result = await loginApi({ phone, password })
    persist(result)
    return result
  }

  /** 从服务端重新拉取身份上下文；未登录时不发请求。 */
  async function refreshContext() {
    if (!token.value) {
      return null
    }
    const context = await getAccessContext()
    saveContext(context)
    return context
  }

  /**
   * 退出登录：先通知服务端吊销令牌；无论成功与否，都会清空本地状态。
   * 服务端失败时仍需清理本地，否则用户无法退出。
   */
  async function logout() {
    try {
      if (token.value) {
        await logoutApi()
      }
    } finally {
      resetState()
      clearSession()
    }
  }

  /** 清空内存中的登录状态，回到未登录的初始值。 */
  function resetState() {
    token.value = ''
    userId.value = ''
    userName.value = ''
    defaultRealm.value = REALM_ONBOARDING
    defaultTenantId.value = ''
    platformRole.value = PLATFORM_ROLE_NONE
    roles.value = []
    tenants.value = []
  }

  return {
    token, userId, userName, defaultRealm, defaultTenantId, platformRole,
    roles, tenants, isLoggedIn, isAdmin, isPlatformAdmin, isPlatformOperator,
    contextFresh, login, refreshContext, logout,
  }
})

function isAdminRoleCode(code: string): boolean {
  return ADMIN_ROLE_KEYWORDS.some((keyword) => code.includes(keyword))
}
