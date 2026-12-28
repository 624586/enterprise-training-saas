<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { ArrowRight, Lock, Phone } from 'lucide-vue-next'
import { useAuthStore } from '../stores/auth'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const formRef = ref<FormInstance>()
const loading = ref(false)
const form = reactive({ phone: '', password: '' })
const rules: FormRules = {
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1\d{10}$/, message: '请输入 11 位手机号', trigger: 'blur' },
  ],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

/** 登录后的默认落点：平台运营去看板，无企业去建企，员工去学习首页，其余去管理概览。 */
function resolveDefaultPath() {
  if (authStore.isPlatformOperator) return '/ops/dashboard'
  if (authStore.tenants.length === 0) return '/admin/tenants'
  return authStore.defaultRealm === 'employee' ? '/learn/home' : '/admin/dashboard'
}

async function submit() {
  if (!formRef.value) return
  await formRef.value.validate()
  loading.value = true
  try {
    await authStore.login(form.phone, form.password)
    ElMessage.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : resolveDefaultPath()
    router.replace(redirect)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="grid min-h-screen place-items-center bg-canvas px-6 py-12">
    <div class="w-full max-w-[400px]">
      <div class="mb-10 flex flex-col items-center text-center">
        <span class="grid size-12 place-items-center rounded-[14px] bg-ink text-white">
          <svg viewBox="0 0 36 36" class="size-6 fill-none stroke-current stroke-[1.8] [stroke-linecap:round] [stroke-linejoin:round]" aria-hidden="true">
            <path d="M7 10.5h14M7 18h10M7 25.5h14" />
            <path d="m23.5 23.5 2.6 2.6 5-6" />
          </svg>
        </span>
        <h1 class="mt-6 text-[32px] font-semibold leading-[1.1] tracking-[-0.025em] text-ink">登录培训运营台</h1>
        <p class="mt-3 text-[15px] text-ink-2">平台运营、企业管理员与员工使用同一账号登录。</p>
      </div>

      <div class="rounded-[18px] bg-surface p-7">
        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" size="large" @keyup.enter="submit">
          <el-form-item label="手机号" prop="phone">
            <el-input v-model="form.phone" maxlength="11" placeholder="请输入手机号" :prefix-icon="Phone" />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input v-model="form.password" type="password" show-password placeholder="请输入密码" :prefix-icon="Lock" />
          </el-form-item>
          <el-button type="primary" class="mt-2 h-11 w-full !text-[15px]" :loading="loading" @click="submit">
            登录
            <ArrowRight :size="16" :stroke-width="2" class="ml-1" />
          </el-button>
        </el-form>
      </div>

      <div class="mt-6 text-center text-sm text-ink-2">
        还没有账号？
        <RouterLink to="/register" class="font-medium text-accent hover:underline">注册账号</RouterLink>
      </div>
      <p class="mt-10 text-center text-xs text-ink-3">企业员工培训 SaaS · 本地部署版</p>
    </div>
  </div>
</template>