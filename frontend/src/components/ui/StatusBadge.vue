<script setup lang="ts">
/**
 * 状态标签：只表达业务状态，颜色由 tone 决定。
 * 使用语义色的低饱和底色，不做边框与阴影。
 */
type Tone = 'neutral' | 'accent' | 'positive' | 'caution' | 'danger'
withDefaults(defineProps<{ tone?: Tone }>(), { tone: 'neutral' })

const toneClass: Record<Tone, string> = {
  neutral: 'bg-[#f0f0f2] text-ink-2',
  accent: 'bg-accent-soft text-accent',
  positive: 'bg-positive-soft text-positive',
  caution: 'bg-caution-soft text-caution',
  danger: 'bg-danger-soft text-danger',
}
</script>

<template>
  <span class="inline-flex h-6 items-center rounded-full px-2.5 text-xs font-medium whitespace-nowrap" :class="toneClass[tone]">
    <slot />
  </span>
</template>