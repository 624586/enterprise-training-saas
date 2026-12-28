<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { ArrowLeft, CheckCircle2, KeyRound, Lock, Phone, User } from 'lucide-vue-next'
import { registerEmployee } from '../api/auth'
import type { EmployeeRegisterForm } from '../api/types'

const router = useRouter()
const formRef = ref<FormInstance>()
const loading = ref(false)
/** 注册成功后的落地提示。 */
const registered = ref(false)
const form = reactive<EmployeeRegisterForm>({ name: '', phone: '', password: '', inviteCode: '' })
const confirmPassword = ref('')

const rules: FormRules = {
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1\d{10}$/, message: '请输入 11 位手机号', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, message: '密码至少 6 位', trigger: 'blur' },
  ],
  inviteCode: [{ required: true, message: '请输入企业邀请码', trigger: 'blur' }],
}

/** 员工注册：账号创建与凭邀请码入企在同一次提交内完成。 */
async function submit() {
  if (!formRef.value) return
  await formRef.value.validate()
  if (confirmPassword.value !== form.password) {
    ElMessage.warning('两次输入的密码不一致')
    return
  }
  loading.value = true
  try {
    await registerEmployee({
      name: form.name,
      phone: form.phone,
      password: form.password,
      inviteCode: form.inviteCode.trim(),
    })
    registered.value = true
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="grid min-h-screen place-items-center bg-canvas px-6 py-12">
    <div class="w-full max-w-[440px]">
      <button type="button" class="mb-8 flex items-center gap-1.5 text-sm text-ink-2 transition-colors hover:text-ink" @click="router.push('/register')">
        <ArrowLeft :size="16" :stroke-width="1.8" />
        返回选择
      </button>

      <template v-if="registered">
        <div class="rounded-[18px] bg-surface p-8 text-center">
          <span class="mx-auto grid size-12 place-items-center rounded-full bg-positive-soft text-positive">
            <CheckCircle2 :size="22" :stroke-width="1.8" />
          </span>
          <h1 class="mt-5 text-[24px] font-semibold tracking-[-0.02em] text-ink">注册成功</h1>
          <p class="mt-3 text-[15px] leading-relaxed text-ink-2">你的账号已加入企业，可以直接登录开始学习。</p>
          <el-button type="primary" class="mt-7 h-10 px-6" @click="router.push({ path: '/login', query: { phone: form.phone } })">去登录</el-button>
        </div>
      </template>

      <template v-else>
        <h1 class="text-[32px] font-semibold leading-[1.1] tracking-[-0.025em] text-ink">员工注册</h1>
        <p class="mt-3 text-[15px] leading-relaxed text-ink-2">需要企业管理员提供的邀请码，注册后会直接加入对应企业。</p>

        <div class="mt-8 rounded-[18px] bg-surface p-7">
          <el-form ref="formRef" :model="form" :rules="rules" label-position="top" size="large" @keyup.enter="submit">
            <el-form-item label="姓名" prop="name">
              <el-input v-model="form.name" placeholder="请输入真实姓名" :prefix-icon="User" />
            </el-form-item>
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="form.phone" maxlength="11" placeholder="用于登录" :prefix-icon="Phone" />
            </el-form-item>
            <div class="grid grid-cols-2 gap-4 max-sm:grid-cols-1 max-sm:gap-0">
              <el-form-item label="密码" prop="password">
                <el-input v-model="form.password" type="password" show-password placeholder="至少 6 位" :prefix-icon="Lock" />
              </el-form-item>
              <el-form-item label="确认密码">
                <el-input v-model="confirmPassword" type="password" show-password placeholder="再次输入" :prefix-icon="Lock" />
              </el-form-item>
            </div>
            <el-form-item label="企业邀请码" prop="inviteCode">
              <el-input v-model="form.inviteCode" placeholder="向企业管理员获取" :prefix-icon="KeyRound" />
            </el-form-item>
            <el-button type="primary" class="mt-2 h-11 w-full !text-[15px]" :loading="loading" @click="submit">注册并加入企业</el-button>
          </el-form>
        </div>

        <p class="mt-6 text-center text-xs leading-relaxed text-ink-3">没有邀请码？请联系企业管理员在「企业 → 邀请员工」中生成。</p>
      </template>
    </div>
  </div>
</template>