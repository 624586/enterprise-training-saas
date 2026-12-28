<script setup lang="ts">
/**
 * 页面标题区：标题 + 说明 + 右侧操作。所有页面统一使用，保证标题的字号与间距一致。
 */
defineProps<{ title: string; description?: string }>()
</script>

<template>
  <header class="flex flex-wrap items-end justify-between gap-4">
    <div class="min-w-0">
      <h1 class="text-[30px] font-semibold leading-tight tracking-[-0.02em] text-ink max-md:text-2xl">{{ title }}</h1>
      <p v-if="description" class="mt-2 max-w-2xl text-[15px] leading-relaxed text-ink-2">{{ description }}</p>
    </div>
    <div v-if="$slots.actions" class="flex flex-wrap items-center gap-2">
      <slot name="actions" />
    </div>
  </header>
</template>