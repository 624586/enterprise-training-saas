import { ref } from 'vue'
import { defineStore } from 'pinia'
import { getUnreadMessageCount } from '../api/messages'

/** 当前员工的未读消息计数，供导航栏和消息页共享。 */
export const useMessagesStore = defineStore('messages', () => {
  const unreadCount = ref(0)

  async function refreshUnreadCount() {
    try {
      unreadCount.value = Number(await getUnreadMessageCount()) || 0
    } catch {
      // 请求层已提示错误；保留现有计数，避免导航瞬间显示为零。
    }
  }

  function setUnreadCount(value: number) {
    unreadCount.value = Math.max(0, value)
  }

  return { unreadCount, refreshUnreadCount, setUnreadCount }
})
