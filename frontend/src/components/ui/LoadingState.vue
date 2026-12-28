<script setup lang="ts">
/**
 * 加载状态：细线进度环，与页面留白保持一致，避免整页遮罩造成的跳动。
 */
defineProps<{ label?: string }>()
</script>

<template>
  <div class="flex items-center justify-center gap-3 py-16 text-sm text-ink-2" role="status" aria-live="polite">
    <span class="size-4 animate-spin rounded-full border-2 border-hairline border-t-accent" />
    <span>{{ label || '加载中' }}</span>
  </div>
</template>