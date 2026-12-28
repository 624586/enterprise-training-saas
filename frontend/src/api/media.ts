import { request } from './http'
import type { MediaFile } from './types'

// 媒体域：上传本地视频/图片，返回可访问地址

/** 把媒体服务返回的站内文件路径转换为经网关访问的完整前端地址。 */
export function resolveMediaUrl(url?: string | null) {
  if (!url) return ''
  if (/^https?:\/\//i.test(url)) return url
  if (url.startsWith('/mds/files/') || url.startsWith('/mds/media/')) {
    const apiBase = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '')
    return `${apiBase}${url}`
  }
  return url
}

/** 为已转码视频获取绑定当前企业的短期 HLS 播放地址。 */
export function getMediaPlayback(id: string) {
  return request<MediaPlayback>({ url: `/mds/media/${id}/playback`, method: 'get' })
}

/** 上传媒体文件，type 默认 video。 */
export function uploadMedia(file: File, type = 'video') {
  const form = new FormData()
  form.append('file', file)
  form.append('type', type)
  return request<MediaFile>({
    url: '/mds/media/upload',
    method: 'post',
    data: form,
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}

export interface MediaPlayback {
  status: string
  url?: string
  expiresAt?: number
}
