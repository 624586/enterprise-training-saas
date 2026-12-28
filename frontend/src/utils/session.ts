// 本地会话存储的键名。所有登录相关信息都保存在 localStorage 中，页面刷新后可恢复。
export const TOKEN_KEY = 'saas.token'
export const USER_ID_KEY = 'saas.userId'
export const USER_NAME_KEY = 'saas.userName'
export const TENANT_ID_KEY = 'saas.tenantId'
export const ACCESS_CONTEXT_KEY = 'saas.accessContext'

const SESSION_KEYS = [TOKEN_KEY, USER_ID_KEY, USER_NAME_KEY, TENANT_ID_KEY, ACCESS_CONTEXT_KEY]

/** 清空全部本地会话信息（登出、令牌失效时调用）。 */
export function clearSession() {
  SESSION_KEYS.forEach((key) => localStorage.removeItem(key))
}
