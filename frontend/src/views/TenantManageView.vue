<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { ArrowLeftRight, Clock3, Copy, RefreshCw, Send, Ticket, UserPlus } from 'lucide-vue-next'
import { createInviteCode } from '../api/tenant'
import { getSeatUsage } from '../api/billing'
import { getMyEnterpriseApplication, submitEnterpriseApplication } from '../api/auth'
import { joinTenant } from '../api/user'
import type { EnterpriseApplication, EnterpriseCompanyForm, SeatUsage, TenantAccess } from '../api/types'
import { useTenantStore } from '../stores/tenant'
import PageHeader from '../components/ui/PageHeader.vue'
import SurfacePanel from '../components/ui/SurfacePanel.vue'
import StatusBadge from '../components/ui/StatusBadge.vue'
import EmptyState from '../components/ui/EmptyState.vue'

const router = useRouter()
const tenantStore = useTenantStore()
/** 当前企业优先，其余按名称排序。 */
const sortedTenants = computed(() => [...tenantStore.accesses].sort((a, b) => {
  if (String(a.tenantId) === tenantStore.activeTenantId) return -1
  if (String(b.tenantId) === tenantStore.activeTenantId) return 1
  return a.tenantName.localeCompare(b.tenantName, 'zh-CN')
}))

/** 当前用户的入驻申请，用于展示审核进度。 */
const application = ref<EnterpriseApplication | null>(null)
/** 当前企业席位用量，用于提示还能邀请多少人。 */
const seatUsage = ref<SeatUsage | null>(null)
const loading = ref(false)
const inviteVisible = ref(false)
const inviteLoading = ref(false)
const inviteCode = ref('')
const inviteMaxTimes = ref(20)
const joinVisible = ref(false)
const joinLoading = ref(false)
const joinFormRef = ref<FormInstance>()
const joinForm = reactive({ inviteCode: '' })
const joinRules: FormRules = {
  inviteCode: [{ required: true, message: '请输入邀请码', trigger: 'blur' }],
}

/** 已登录用户重新提交入驻申请。 */
const applyVisible = ref(false)
const applyLoading = ref(false)
const applyFormRef = ref<FormInstance>()
const applyForm = reactive<EnterpriseCompanyForm>({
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
const applyRules: FormRules = {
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
const industryOptions = ['互联网/软件', '制造业', '金融', '教育培训', '医疗健康', '零售/电商', '物流运输', '其他']
const scaleOptions = ['1-50 人', '51-200 人', '201-500 人', '501-1000 人', '1000 人以上']

/** 入驻申请状态到文案与徽标语义的映射。 */
function applicationMeta(status: number): { text: string; tone: 'positive' | 'caution' | 'danger' | 'neutral' } {
  if (status === 1) return { text: '已通过', tone: 'positive' }
  if (status === 2) return { text: '已驳回', tone: 'danger' }
  return { text: '审核中', tone: 'caution' }
}

/** 按企业身份区域跳转。 */
function goByAccess(access?: TenantAccess) {
  router.replace(access?.realm === 'employee' ? '/learn/home' : '/admin/dashboard')
}

/** 切换当前企业。 */
function switchTenant(id: string) {
  tenantStore.setActiveTenant(id)
  const access = tenantStore.accessFor(id)
  ElMessage.success(`已切换到 ${access?.tenantName || '企业'}`)
  goByAccess(access)
}

/** 加载企业列表与入驻申请；申请查询失败不影响企业列表展示。 */
async function load() {
  loading.value = true
  try {
    await tenantStore.loadTenants()
    try {
      application.value = await getMyEnterpriseApplication()
    } catch {
      application.value = null
    }
    if (tenantStore.activeTenantId) {
      try {
        seatUsage.value = await getSeatUsage(tenantStore.activeTenantId)
      } catch {
        seatUsage.value = null
      }
    }
  } finally {
    loading.value = false
  }
}

/** 生成邀请码，供员工注册或入企使用。 */
async function generateInvite() {
  if (!tenantStore.activeTenantId) return
  inviteLoading.value = true
  try {
    const invite = await createInviteCode({ maxTimes: inviteMaxTimes.value })
    inviteCode.value = invite.code
    inviteVisible.value = true
  } finally {
    inviteLoading.value = false
  }
}

async function copyInvite() {
  await navigator.clipboard.writeText(inviteCode.value)
  ElMessage.success('邀请码已复制')
}

/** 使用邀请码加入已有企业。 */
async function submitJoin() {
  if (!joinFormRef.value) return
  await joinFormRef.value.validate()
  joinLoading.value = true
  try {
    const member = await joinTenant(joinForm.inviteCode.trim())
    await tenantStore.loadTenants()
    tenantStore.setActiveTenant(String(member.tenantId))
    joinVisible.value = false
    joinForm.inviteCode = ''
    ElMessage.success('已加入企业')
    goByAccess(tenantStore.accessFor(String(member.tenantId)))
  } finally {
    joinLoading.value = false
  }
}

/** 打开入驻申请对话框；驳回时回填上一次的资料。 */
function openApply() {
  applyForm.companyName = application.value?.companyName || ''
  applyForm.companyCode = application.value?.companyCode || ''
  applyForm.contactName = application.value?.contactName || ''
  applyForm.contactPhone = application.value?.contactPhone || ''
  applyForm.industry = application.value?.industry || ''
  applyForm.employeeScale = application.value?.employeeScale || ''
  applyForm.city = application.value?.city || ''
  applyForm.address = application.value?.address || ''
  applyForm.socialCreditCode = application.value?.socialCreditCode || ''
  applyForm.remark = ''
  applyVisible.value = true
}

/** 提交入驻申请，成功后刷新页面状态为审核中。 */
async function submitApply() {
  if (!applyFormRef.value) return
  await applyFormRef.value.validate()
  applyLoading.value = true
  try {
    await submitEnterpriseApplication({ ...applyForm })
    applyVisible.value = false
    ElMessage.success('入驻申请已提交，请等待平台审核')
    await load()
  } finally {
    applyLoading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="flex flex-col gap-10" v-loading="loading">
    <PageHeader title="企业" description="企业由平台审核后创建，管理员无法自行新增或修改企业信息。">
      <template #actions>
        <el-button :icon="RefreshCw" @click="load">刷新</el-button>
        <el-button
          v-if="!tenantStore.tenants.length && (!application || application.status === 2)"
          type="primary"
          :icon="Send"
          @click="openApply"
        >
          提交入驻申请
        </el-button>
        <el-button
          v-if="tenantStore.activeTenantId"
          type="primary"
          :icon="UserPlus"
          :loading="inviteLoading"
          @click="generateInvite"
        >
          邀请员工
        </el-button>
      </template>
    </PageHeader>

    <!-- 入驻审核状态 -->
    <SurfacePanel v-if="application" title="入驻申请">
      <div class="flex flex-wrap items-start gap-4">
        <span
          class="grid size-10 shrink-0 place-items-center rounded-full"
          :class="application.status === 2 ? 'bg-danger-soft text-danger' : application.status === 1 ? 'bg-positive-soft text-positive' : 'bg-caution-soft text-caution'"
        >
          <Clock3 :size="18" :stroke-width="1.8" />
        </span>
        <div class="min-w-0 flex-1">
          <div class="flex flex-wrap items-center gap-2">
            <p class="text-[15px] font-semibold text-ink">{{ application.companyName }}</p>
            <StatusBadge :tone="applicationMeta(application.status).tone">{{ applicationMeta(application.status).text }}</StatusBadge>
          </div>
          <p v-if="application.status === 0" class="mt-1.5 text-sm leading-relaxed text-ink-2">
            平台正在审核企业资料。审核通过后，系统会自动创建企业并将你的账号绑定为管理员，其余功能随即可用。
          </p>
          <template v-else-if="application.status === 2">
            <p class="mt-1.5 text-sm leading-relaxed text-ink-2">申请未通过：{{ application.rejectReason || '资料不完整' }}</p>
            <el-button type="primary" class="mt-3" :icon="Send" @click="openApply">修改并重新提交</el-button>
          </template>
          <p v-else class="mt-1.5 text-sm leading-relaxed text-ink-2">审核已通过，企业已创建并绑定到你的账号。</p>
          <p class="mt-2 text-xs tabular-nums text-ink-3">提交于 {{ application.createTime }}</p>
        </div>
      </div>
    </SurfacePanel>

    <SurfacePanel title="企业空间" :description="`共 ${tenantStore.tenants.length} 个企业`">
      <div v-if="sortedTenants.length" class="divide-y divide-divider">
        <div v-for="row in sortedTenants" :key="row.tenantId" class="flex flex-wrap items-center gap-4 py-4">
          <span class="grid size-9 shrink-0 place-items-center rounded-[10px] bg-accent-soft text-sm font-semibold text-accent">
            {{ row.tenantName.slice(0, 1) }}
          </span>
          <div class="min-w-0 flex-1">
            <p class="truncate text-[14px] font-medium text-ink">{{ row.tenantName }}</p>
            <p class="truncate text-xs text-ink-3">{{ row.tenantCode }}</p>
          </div>
          <StatusBadge :tone="row.realm === 'admin' ? 'accent' : 'neutral'">{{ row.realm === 'admin' ? '管理端' : '员工端' }}</StatusBadge>
          <span class="hidden text-xs text-ink-2 sm:inline">{{ row.roleName }}</span>
          <StatusBadge v-if="String(row.tenantId) === tenantStore.activeTenantId" tone="accent">当前</StatusBadge>
          <el-button v-else text type="primary" :icon="ArrowLeftRight" @click="switchTenant(String(row.tenantId))">切换</el-button>
        </div>
      </div>
      <EmptyState
        v-else
        :title="application?.status === 0 ? '入驻申请审核中' : '还没有加入企业'"
        :description="application?.status === 0
          ? '平台审核通过后会自动创建企业并绑定你的账号，审核期间其余管理功能暂不可用。'
          : '企业管理员可提交入驻申请等待平台审核；员工可使用企业邀请码直接加入。'"
      >
        <template #action>
          <div class="flex flex-wrap items-center justify-center gap-2">
            <el-button v-if="!application || application.status === 2" type="primary" :icon="Send" @click="openApply">
              {{ application?.status === 2 ? '重新提交申请' : '提交入驻申请' }}
            </el-button>
            <el-button :icon="Ticket" @click="joinVisible = true">使用邀请码入企</el-button>
          </div>
        </template>
      </EmptyState>
    </SurfacePanel>

    <!-- 邀请员工 -->
    <el-dialog v-model="inviteVisible" title="邀请员工加入" width="440px">
      <p class="mb-3 text-sm leading-relaxed text-ink-2">把邀请码发给员工，员工在注册页填写后即可直接加入企业。</p>
      <p v-if="seatUsage" class="mb-5 rounded-[10px] bg-canvas px-3 py-2 text-sm text-ink-2">
        当前席位：已用 <span class="font-semibold tabular-nums text-ink">{{ seatUsage.usedSeats }}</span> / 共
        <span class="font-semibold tabular-nums text-ink">{{ seatUsage.seats }}</span>，剩余
        <span class="font-semibold tabular-nums text-accent">{{ seatUsage.remainingSeats }}</span> 个可邀请名额
      </p>
      <el-form label-position="top">
        <el-form-item label="邀请码">
          <el-input :model-value="inviteCode" readonly>
            <template #append>
              <el-button :icon="Copy" @click="copyInvite">复制</el-button>
            </template>
          </el-input>
        </el-form-item>
        <el-form-item label="最多使用次数">
          <el-input-number v-model="inviteMaxTimes" :min="1" :max="1000" :controls="false" class="!w-full" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="inviteVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 邀请码入企 -->
    <el-dialog v-model="joinVisible" title="使用邀请码加入企业" width="450px" destroy-on-close>
      <el-form ref="joinFormRef" :model="joinForm" :rules="joinRules" label-position="top">
        <el-form-item label="企业邀请码" prop="inviteCode">
          <el-input v-model="joinForm.inviteCode" placeholder="请输入管理员提供的邀请码" :prefix-icon="Ticket" @keyup.enter="submitJoin" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="joinVisible = false">取消</el-button>
        <el-button type="primary" :loading="joinLoading" @click="submitJoin">加入企业</el-button>
      </template>
    </el-dialog>

    <!-- 提交入驻申请 -->
    <el-dialog v-model="applyVisible" title="提交入驻申请" width="620px" destroy-on-close>
      <p class="mb-5 text-sm leading-relaxed text-ink-2">提交后由平台审核。审核通过前不会创建企业，也不会占用任何企业功能。</p>
      <el-form ref="applyFormRef" :model="applyForm" :rules="applyRules" label-position="top">
        <div class="grid grid-cols-2 gap-x-4 max-sm:grid-cols-1">
          <el-form-item label="企业名称" prop="companyName"><el-input v-model="applyForm.companyName" /></el-form-item>
          <el-form-item label="企业编码" prop="companyCode"><el-input v-model="applyForm.companyCode" placeholder="英文编码" /></el-form-item>
        </div>
        <div class="grid grid-cols-2 gap-x-4 max-sm:grid-cols-1">
          <el-form-item label="联系人" prop="contactName"><el-input v-model="applyForm.contactName" /></el-form-item>
          <el-form-item label="联系电话" prop="contactPhone"><el-input v-model="applyForm.contactPhone" /></el-form-item>
        </div>
        <div class="grid grid-cols-2 gap-x-4 max-sm:grid-cols-1">
          <el-form-item label="所属行业" prop="industry">
            <el-select v-model="applyForm.industry" class="w-full">
              <el-option v-for="item in industryOptions" :key="item" :label="item" :value="item" />
            </el-select>
          </el-form-item>
          <el-form-item label="企业规模" prop="employeeScale">
            <el-select v-model="applyForm.employeeScale" class="w-full">
              <el-option v-for="item in scaleOptions" :key="item" :label="item" :value="item" />
            </el-select>
          </el-form-item>
        </div>
        <div class="grid grid-cols-2 gap-x-4 max-sm:grid-cols-1">
          <el-form-item label="所在城市" prop="city"><el-input v-model="applyForm.city" /></el-form-item>
          <el-form-item label="统一社会信用代码"><el-input v-model="applyForm.socialCreditCode" placeholder="选填" /></el-form-item>
        </div>
        <el-form-item label="详细地址" prop="address"><el-input v-model="applyForm.address" /></el-form-item>
        <el-form-item label="申请备注"><el-input v-model="applyForm.remark" type="textarea" :rows="3" placeholder="选填" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" :loading="applyLoading" @click="submitApply">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>
