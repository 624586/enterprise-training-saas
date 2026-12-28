import axios, { type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import type { R } from './types'
import { clearSession, TENANT_ID_KEY, TOKEN_KEY } from '../utils/session'

/** 业务成功码：后端 R 包装中 code 为 200 表示成功。 */
const BIZ_SUCCESS_CODE = 200
/** 未登录或令牌失效。 */
const UNAUTHORIZED_CODE = 401
/** 无权限。 */
const FORBIDDEN_CODE = 403
/** 登录页路径，已在登录页时不再重复跳转。 */
const LOGIN_PATH = '/login'

// 统一请求客户端：所有业务接口都通过它发出，并集中处理鉴权头与错误提示
const client = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 20000,
})

// 请求拦截：自动携带登录令牌与当前企业 ID
client.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  const tenantId = localStorage.getItem(TENANT_ID_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  if (tenantId) {
    config.headers['tenant-id'] = tenantId
  }
  return config
})

/** 登录失效：清空本地会话，并跳转登录页。 */
function handleSessionExpired() {
  clearSession()
  if (!window.location.pathname.startsWith(LOGIN_PATH)) {
    window.location.href = LOGIN_PATH
  }
}

/**
 * 业务响应拦截：HTTP 200 但业务码不是 200 时同样视为失败。
 * 没有 code 字段的响应（如文件下载）视为成功，直接放行。
 */
client.interceptors.response.use(
  (response) => {
    const payload = response.data as R<unknown> | undefined
    const isBizSuccess = !payload || typeof payload.code !== 'number' || payload.code === BIZ_SUCCESS_CODE
    if (isBizSuccess) {
      return response
    }

    if (payload.code === UNAUTHORIZED_CODE) {
      handleSessionExpired()
    }
    const message = payload.msg || '请求失败'
    ElMessage.error(message)
    return Promise.reject(new Error(message))
  },
  // HTTP 层失败：按状态码给出对应提示
  (error) => {
    const status = error.response?.status
    if (status === UNAUTHORIZED_CODE) {
      handleSessionExpired()
      ElMessage.error('登录已失效，请重新登录')
      return Promise.reject(error)
    }
    if (status === FORBIDDEN_CODE) {
      ElMessage.error('当前账号没有该操作权限')
      return Promise.reject(error)
    }

    const serverMessage = error.response?.data?.msg || error.response?.data?.message
    ElMessage.error(serverMessage || error.message || '网络请求失败')
    return Promise.reject(error)
  },
)

/** 发起请求并直接返回业务数据（剥掉外层 R 包装）。 */
export async function request<T>(config: AxiosRequestConfig): Promise<T> {
  const response = await client.request<R<T>>(config)
  return response.data.data
}
