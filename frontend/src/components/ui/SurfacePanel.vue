<script setup lang="ts">
/**
 * 内容面板：白色卡片，无阴影，只用一像素分隔线区分层次。
 * 面板内的头部与内容区通过 header / body 插槽统一内边距。
 */
defineProps<{ title?: string; description?: string }>()
</script>

<template>
  <section class="overflow-hidden rounded-[18px] bg-surface">
    <div v-if="title || $slots.header || $slots.actions" class="flex flex-wrap items-center justify-between gap-3 px-6 pt-5 pb-4">
      <slot name="header">
        <div class="min-w-0">
          <h2 class="text-[17px] font-semibold tracking-[-0.01em] text-ink">{{ title }}</h2>
          <p v-if="description" class="mt-0.5 text-[13px] text-ink-2">{{ description }}</p>
        </div>
      </slot>
      <div v-if="$slots.actions" class="flex items-center gap-2">
        <slot name="actions" />
      </div>
    </div>
    <div class="px-6 pb-6" :class="{ 'pt-6': !title && !$slots.header && !$slots.actions }">
      <slot />
    </div>
  </section>
</template>