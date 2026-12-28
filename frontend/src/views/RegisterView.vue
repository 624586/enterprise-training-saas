<script setup lang="ts">
import { useRouter } from 'vue-router'
import { ArrowLeft, ArrowRight, Building2, UserRound } from 'lucide-vue-next'

const router = useRouter()
</script>

<template>
  <div class="grid min-h-screen place-items-center bg-canvas px-6 py-12">
    <div class="w-full max-w-[520px]">
      <button type="button" class="mb-8 flex items-center gap-1.5 text-sm text-ink-2 transition-colors hover:text-ink" @click="router.push('/login')">
        <ArrowLeft :size="16" :stroke-width="1.8" />
        返回登录
      </button>

      <h1 class="text-[32px] font-semibold leading-[1.1] tracking-[-0.025em] text-ink">选择注册类型</h1>
      <p class="mt-3 text-[15px] leading-relaxed text-ink-2">企业管理员需要提交企业资料并等待平台审核；员工需要企业提供的邀请码。</p>

      <div class="mt-8 grid gap-3">
        <button
          type="button"
          class="group flex w-full items-start gap-4 rounded-[18px] bg-surface p-6 text-left transition-shadow duration-[160ms] hover:shadow-[0_2px_12px_rgba(0,0,0,0.06)]"
          @click="router.push('/register/enterprise')"
        >
          <span class="grid size-11 shrink-0 place-items-center rounded-[12px] bg-accent-soft text-accent">
            <Building2 :size="20" :stroke-width="1.8" />
          </span>
          <span class="min-w-0 flex-1">
            <span class="flex items-center gap-2">
              <b class="text-[16px] font-semibold text-ink">企业管理员</b>
              <span class="rounded-full bg-caution-soft px-2 py-0.5 text-[11px] font-medium text-caution">需审核</span>
            </span>
            <span class="mt-1 block text-sm leading-relaxed text-ink-2">提交公司名称、联系人等信息，平台审核通过后自动创建企业并绑定为管理员。</span>
          </span>
          <ArrowRight :size="18" :stroke-width="1.8" class="mt-1 shrink-0 text-ink-3 transition-colors group-hover:text-accent" />
        </button>

        <button
          type="button"
          class="group flex w-full items-start gap-4 rounded-[18px] bg-surface p-6 text-left transition-shadow duration-[160ms] hover:shadow-[0_2px_12px_rgba(0,0,0,0.06)]"
          @click="router.push('/register/employee')"
        >
          <span class="grid size-11 shrink-0 place-items-center rounded-[12px] bg-canvas text-ink-2">
            <UserRound :size="20" :stroke-width="1.8" />
          </span>
          <span class="min-w-0 flex-1">
            <span class="flex items-center gap-2">
              <b class="text-[16px] font-semibold text-ink">员工</b>
              <span class="rounded-full bg-canvas px-2 py-0.5 text-[11px] font-medium text-ink-3">需要邀请码</span>
            </span>
            <span class="mt-1 block text-sm leading-relaxed text-ink-2">填写企业管理员提供的邀请码，注册后直接加入对应企业，无需审核。</span>
          </span>
          <ArrowRight :size="18" :stroke-width="1.8" class="mt-1 shrink-0 text-ink-3 transition-colors group-hover:text-accent" />
        </button>
      </div>

      <p class="mt-8 text-center text-xs text-ink-3">已有账号？<RouterLink to="/login" class="text-accent hover:underline">直接登录</RouterLink></p>
    </div>
  </div>
</template>