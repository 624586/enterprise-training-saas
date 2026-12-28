<script setup lang="ts">
/**
 * 错误状态：说明出了什么问题，并提供重试。错误原因由请求层已提示，这里只给出恢复动作。
 */
defineProps<{ title?: string; description?: string }>()
defineEmits<{ retry: [] }>()
</script>

<template>
  <div class="flex flex-col items-center justify-center px-6 py-16 text-center">
    <p class="text-[17px] font-semibold text-ink">{{ title || '加载失败' }}</p>
    <p class="mt-2 max-w-sm text-sm leading-relaxed text-ink-2">{{ description || '请检查网络后重试。' }}</p>
    <button type="button" class="mt-6 h-9 rounded-full bg-ink px-5 text-sm font-medium text-white transition-colors hover:bg-ink-2" @click="$emit('retry')">重试</button>
  </div>
</template>