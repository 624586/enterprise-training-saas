<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { ArrowLeft, CheckCircle2, Lock, Phone, User } from 'lucide-vue-next'
import { registerEnterpriseAdmin } from '../api/auth'
import type { EnterpriseApplyForm } from '../api/types'

const router = useRouter()
const formRef = ref<FormInstance>()
const loading = ref(false)
/** 提交成功后展示审核提示，避免用户误以为已经可以直接登录。 */
const submitted = ref(false)
const form = reactive<EnterpriseApplyForm>({
  name: '',
  phone: '',
  password: '',
  companyName: '',
  companyCode: '',
  contactName: '',
  contactPhone: '',
  industry: '',
  employeeScale: '',
  city: '',
  address: '',
  socialCreditCode: '',
  remark: '',
})
const confirmPassword = ref('')

const industryOptions = ['互联网/软件', '制造业', '金融', '教育培训', '医疗健康', '零售/电商', '物流运输', '其他']
const scaleOptions = ['1-50 人', '51-200 人', '201-500 人', '501-1000 人', '1000 人以上']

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
  companyName: [{ required: true, message: '请输入企业名称', trigger: 'blur' }],
  companyCode: [
    { required: true, message: '请输入企业编码', trigger: 'blur' },
    { pattern: /^[a-zA-Z0-9-]+$/, message: '编码仅支持字母、数字和短横线', trigger: 'blur' },
  ],
  contactName: [{ required: true, message: '请输入联系人姓名', trigger: 'blur' }],
  contactPhone: [{ required: true, message: '请输入联系电话', trigger: 'blur' }],
  industry: [{ required: true, message: '请选择所属行业', trigger: 'change' }],
  employeeScale: [{ required: true, message: '请选择企业规模', trigger: 'change' }],
  city: [{ required: true, message: '请输入所在城市', trigger: 'blur' }],
  address: [{ required: true, message: '请输入详细地址', trigger: 'blur' }],
}

/** 提交入驻申请：账号与公司资料一次性提交，审核通过前不会创建企业。 */
async function submit() {
  if (!formRef.value) return
  await formRef.value.validate()
  if (confirmPassword.value !== form.password) {
    ElMessage.warning('两次输入的密码不一致')
    return
  }
  loading.value = true
  try {
    await registerEnterpriseAdmin({ ...form })
    submitted.value = true
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="grid min-h-screen place-items-center bg-canvas px-6 py-12">
    <div class="w-full max-w-[560px]">
      <button type="button" class="mb-8 flex items-center gap-1.5 text-sm text-ink-2 transition-colors hover:text-ink" @click="router.push('/register')">
        <ArrowLeft :size="16" :stroke-width="1.8" />
        返回选择
      </button>

      <template v-if="submitted">
        <div class="rounded-[18px] bg-surface p-8 text-center">
          <span class="mx-auto grid size-12 place-items-center rounded-full bg-positive-soft text-positive">
            <CheckCircle2 :size="22" :stroke-width="1.8" />
          </span>
          <h1 class="mt-5 text-[24px] font-semibold tracking-[-0.02em] text-ink">入驻申请已提交</h1>
          <p class="mt-3 text-[15px] leading-relaxed text-ink-2">
            平台管理员会审核「{{ form.companyName }}」的资料。审核通过后，系统会自动创建企业并将你的账号绑定为企业管理员。
          </p>
          <p class="mt-2 text-sm text-ink-3">审核前无法登录企业端，请耐心等待。</p>
          <el-button type="primary" class="mt-7 h-10 px-6" @click="router.push('/login')">去登录页</el-button>
        </div>
      </template>

      <template v-else>
        <h1 class="text-[32px] font-semibold leading-[1.1] tracking-[-0.025em] text-ink">企业管理员注册</h1>
        <p class="mt-3 text-[15px] leading-relaxed text-ink-2">填写管理员账号与企业资料，提交后由平台审核。审核通过才会创建企业。</p>

        <div class="mt-8 rounded-[18px] bg-surface p-7">
          <el-form ref="formRef" :model="form" :rules="rules" label-position="top" size="large">
            <p class="mb-4 text-[13px] font-medium text-ink-2">管理员账号</p>
            <div class="grid grid-cols-2 gap-x-4 max-sm:grid-cols-1">
              <el-form-item label="姓名" prop="name">
                <el-input v-model="form.name" placeholder="例如：王敏" :prefix-icon="User" />
              </el-form-item>
              <el-form-item label="手机号" prop="phone">
                <el-input v-model="form.phone" maxlength="11" placeholder="用于登录" :prefix-icon="Phone" />
              </el-form-item>
            </div>
            <div class="grid grid-cols-2 gap-x-4 max-sm:grid-cols-1">
              <el-form-item label="密码" prop="password">
                <el-input v-model="form.password" type="password" show-password placeholder="至少 6 位" :prefix-icon="Lock" />
              </el-form-item>
              <el-form-item label="确认密码">
                <el-input v-model="confirmPassword" type="password" show-password placeholder="再次输入" :prefix-icon="Lock" />
              </el-form-item>
            </div>

            <p class="mt-4 mb-4 border-t border-divider pt-5 text-[13px] font-medium text-ink-2">企业资料</p>
            <div class="grid grid-cols-2 gap-x-4 max-sm:grid-cols-1">
              <el-form-item label="企业名称" prop="companyName">
                <el-input v-model="form.companyName" placeholder="营业执照上的名称" />
              </el-form-item>
              <el-form-item label="企业编码" prop="companyCode">
                <el-input v-model="form.companyCode" placeholder="英文编码，例如 yuanchuan" />
              </el-form-item>
            </div>
            <div class="grid grid-cols-2 gap-x-4 max-sm:grid-cols-1">
              <el-form-item label="联系人" prop="contactName">
                <el-input v-model="form.contactName" placeholder="选填可与管理员不同" />
              </el-form-item>
              <el-form-item label="联系电话" prop="contactPhone">
                <el-input v-model="form.contactPhone" placeholder="企业联系电话" />
              </el-form-item>
            </div>
            <div class="grid grid-cols-2 gap-x-4 max-sm:grid-cols-1">
              <el-form-item label="所属行业" prop="industry">
                <el-select v-model="form.industry" placeholder="请选择" class="w-full">
                  <el-option v-for="item in industryOptions" :key="item" :label="item" :value="item" />
                </el-select>
              </el-form-item>
              <el-form-item label="企业规模" prop="employeeScale">
                <el-select v-model="form.employeeScale" placeholder="请选择" class="w-full">
                  <el-option v-for="item in scaleOptions" :key="item" :label="item" :value="item" />
                </el-select>
              </el-form-item>
            </div>
            <div class="grid grid-cols-2 gap-x-4 max-sm:grid-cols-1">
              <el-form-item label="所在城市" prop="city">
                <el-input v-model="form.city" placeholder="例如：杭州" />
              </el-form-item>
              <el-form-item label="统一社会信用代码">
                <el-input v-model="form.socialCreditCode" placeholder="选填" />
              </el-form-item>
            </div>
            <el-form-item label="详细地址" prop="address">
              <el-input v-model="form.address" placeholder="街道、楼栋等" />
            </el-form-item>
            <el-form-item label="申请备注">
              <el-input v-model="form.remark" type="textarea" :rows="3" placeholder="选填，可说明使用场景或特殊需求" />
            </el-form-item>

            <el-button type="primary" class="mt-2 h-11 w-full !text-[15px]" :loading="loading" @click="submit">提交入驻申请</el-button>
          </el-form>
        </div>
      </template>
    </div>
  </div>
</template>