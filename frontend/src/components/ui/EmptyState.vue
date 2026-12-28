<script setup lang="ts">
/**
 * 空状态：说明当前为空的原因，并给出下一步动作。不使用插画与装饰图形。
 */
defineProps<{ title: string; description?: string }>()
</script>

<template>
  <div class="flex flex-col items-center justify-center px-6 py-16 text-center">
    <p class="text-[17px] font-semibold text-ink">{{ title }}</p>
    <p v-if="description" class="mt-2 max-w-sm text-sm leading-relaxed text-ink-2">{{ description }}</p>
    <div v-if="$slots.action" class="mt-6">
      <slot name="action" />
    </div>
  </div>
</template>