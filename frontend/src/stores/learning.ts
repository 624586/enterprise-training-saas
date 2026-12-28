import { ref } from 'vue'
import { defineStore } from 'pinia'

/**
 * 学习数据变更标记。
 * <p>完成小节、提交考试等操作后自增版本号，首页、我的课程、我的成长监听后重新加载，
 * 避免各页面各自缓存导致状态不一致。</p>
 */
export const useLearningStore = defineStore('learning', () => {
  const version = ref(0)

  /** 通知其它页面学习数据已变化。 */
  function markChanged() {
    version.value += 1
  }

  return { version, markChanged }
})
