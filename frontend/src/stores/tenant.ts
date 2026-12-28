import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import type { Tenant, TenantAccess } from '../api/types'
import { useAuthStore } from './auth'
import { TENANT_ID_KEY } from '../utils/session'

/** 员工区（学习端）与管理区（企业后台）的首页路径。 */
const EMPLOYEE_HOME = '/learn/home'
const ADMIN_HOME = '/admin/dashboard'
/** 没有任何企业的用户只能进入企业管理页（引导建企或加入）。 */
const ONBOARDING_HOME = '/admin/tenants'

/**
 * 当前企业状态：记录用户选中的企业 ID，并根据企业的访问身份决定首页与分区。
 * 企业列表本身来自身份上下文（authStore.tenants），这里不单独请求。
 */
export const useTenantStore = defineStore('tenant', () => {
  const authStore = useAuthStore()
  const activeTenantId = ref(localStorage.getItem(TENANT_ID_KEY) || '')
  const loading = ref(false)

  const accesses = computed<TenantAccess[]>(() => authStore.tenants)

  /** 把企业访问记录转换为企业列表展示所需的结构。 */
  const tenants = computed<Tenant[]>(() => accesses.value.map((access) => ({
    id: String(access.tenantId),
    name: access.tenantName,
    code: access.tenantCode,
    logo: access.tenantLogo,
    status: access.tenantStatus,
    expireTime: access.expireTime,
  })))

  const currentAccess = computed(() => findAccess(activeTenantId.value))
  const currentTenant = computed(() => tenants.value.find((item) => String(item.id) === activeTenantId.value))

  /** 当前区域：有当前企业时取其身份；否则有企业按员工区处理，没有企业为引导区。 */
  const currentRealm = computed<TenantAccess['realm'] | 'onboarding'>(() => {
    if (currentAccess.value) {
      return currentAccess.value.realm
    }
    return accesses.value.length ? 'employee' : 'onboarding'
  })

  /** 登录后的首页：没有企业去建企页；员工进学习首页；管理员进后台概览。 */
  const homePath = computed(() => {
    if (!accesses.value.length) {
      return ONBOARDING_HOME
    }
    return currentAccess.value?.realm === 'employee' ? EMPLOYEE_HOME : ADMIN_HOME
  })

  /** 切换当前企业；传入空值时清除选择。 */
  function setActiveTenant(id: string) {
    activeTenantId.value = id ? String(id) : ''
    if (activeTenantId.value) {
      localStorage.setItem(TENANT_ID_KEY, activeTenantId.value)
    } else {
      localStorage.removeItem(TENANT_ID_KEY)
    }
  }

  /** 按企业 ID 查找访问记录（ID 统一按字符串比较）。 */
  function accessFor(id: string) {
    return findAccess(id)
  }

  function findAccess(id: string): TenantAccess | undefined {
    return accesses.value.find((item) => String(item.tenantId) === String(id))
  }

  /**
   * 刷新身份并校正当前企业：当前选择不在列表中时，回退到默认企业，
   * 默认企业也没有则取列表第一个。
   */
  async function loadTenants() {
    loading.value = true
    try {
      await authStore.refreshContext()
      const isActiveValid = Boolean(findAccess(activeTenantId.value))
      if (!isActiveValid) {
        const preferred = authStore.defaultTenantId || accesses.value[0]?.tenantId || ''
        setActiveTenant(String(preferred))
      }
      return tenants.value
    } finally {
      loading.value = false
    }
  }

  function reset() {
    setActiveTenant('')
  }

  return {
    accesses, tenants, activeTenantId, currentAccess, currentTenant, currentRealm,
    homePath, loading, setActiveTenant, accessFor, loadTenants, reset,
  }
})
