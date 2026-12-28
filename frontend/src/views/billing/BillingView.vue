<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { RefreshCw, ShoppingCart } from 'lucide-vue-next'
import {
  createSubscriptionOrder,
  getBillPage,
  getCurrentSubscription,
  getInvoiceApplicationPage,
  getSeatPricing,
  getSeatUsage,
  getTenantCoupons,
  mockPayCallback,
  prepay,
  applyForInvoice,
  scheduleSeatReduction,
} from '../../api/billing'
import { redeemExchangeCode } from '../../api/promotion'
import type { Bill, InvoiceApplication, SeatPricing, SeatUsage, SubscriptionInfo, TenantCoupon } from '../../api/types'
import { useTenantStore } from '../../stores/tenant'
import PageHeader from '../../components/ui/PageHeader.vue'
import SurfacePanel from '../../components/ui/SurfacePanel.vue'
import StatusBadge from '../../components/ui/StatusBadge.vue'
import EmptyState from '../../components/ui/EmptyState.vue'

const tenantStore = useTenantStore()
const loading = ref(false)
const paying = ref(false)
const redeeming = ref(false)
const exchangeCode = ref('')
const redemptionResult = ref('')
const pricing = ref<SeatPricing | null>(null)
const subscription = ref<SubscriptionInfo | null>(null)
const seatUsage = ref<SeatUsage | null>(null)
const bills = ref<Bill[]>([])
const billTotal = ref(0)
const coupons = ref<TenantCoupon[]>([])
const invoiceApplications = ref<InvoiceApplication[]>([])
const invoiceDialog = ref(false)
const invoiceSubmitting = ref(false)
const invoiceForm = reactive({ billId: '', invoiceTitle: '', taxNumber: '' })

/** 购买表单：目标席位数、购买月数和企业共享订阅券。 */
const form = reactive({ seats: 5, months: 12, userCouponId: '' })

const hasActiveSubscription = computed(() => Boolean(
  subscription.value?.status === 1
  && subscription.value.endTime
  && new Date(subscription.value.endTime.replace(' ', 'T')).getTime() > Date.now(),
))
const isSeatUpgrade = computed(() => Boolean(hasActiveSubscription.value && subscription.value
  && form.seats > subscription.value.seats))
const isSeatReduction = computed(() => Boolean(hasActiveSubscription.value && subscription.value
  && form.seats < subscription.value.seats))
const selectedCoupon = computed(() => coupons.value.find((coupon) => coupon.id === form.userCouponId))

/** 根据优惠券类型显示减免金额或折扣折数。 */
function couponBenefit(coupon: TenantCoupon) {
  if (coupon.type === 1) return `减 ${money(coupon.discount)}`
  const raw = Number(coupon.discount || 0)
  const fold = raw > 1 ? raw : raw * 10
  return `${Number.isInteger(fold) ? fold.toFixed(0) : fold.toFixed(1)} 折`
}

/** 实时估算原价：增加席位按剩余期限折算，其余情况按席位与月数计价。 */
const estimatedSubtotal = computed(() => {
  const unitPrice = pricing.value?.unitPricePerYear || 0
  if (isSeatUpgrade.value && subscription.value?.endTime) {
    const remaining = Math.max(0, new Date(subscription.value.endTime.replace(' ', 'T')).getTime() - Date.now())
    return (unitPrice * (form.seats - (subscription.value.seats || 0)) * remaining) / (365 * 24 * 60 * 60 * 1000)
  }
  if (isSeatReduction.value) return 0
  return (unitPrice * form.seats * form.months) / 12
})

/** 估算优惠券抵扣额，最终金额仍以服务端核销结果为准。 */
const estimatedDiscount = computed(() => {
  const coupon = selectedCoupon.value
  const amount = estimatedSubtotal.value
  if (!coupon || amount <= 0) return 0
  if (coupon.type === 1) {
    if (amount < Number(coupon.threshold || 0)) return 0
    return Math.min(amount, Number(coupon.discount || 0))
  }
  const raw = Number(coupon.discount || 0)
  const rate = raw > 1 ? raw / 10 : raw
  return Math.min(amount, amount * (1 - rate))
})
const estimatedAmount = computed(() => Math.max(0, estimatedSubtotal.value - estimatedDiscount.value))
const purchaseLabel = computed(() => {
  if (isSeatReduction.value) return `安排到期降至 ${form.seats} 席`
  if (isSeatUpgrade.value) return `补差价并增加至 ${form.seats} 席`
  if (hasActiveSubscription.value) return '续费订阅'
  return '立即购买'
})
const invoicesByBillId = computed(() => {
  const result = new Map<string, InvoiceApplication>()
  for (const application of invoiceApplications.value) {
    if (!result.has(String(application.billId))) result.set(String(application.billId), application)
  }
  return result
})

/** 订阅状态文案。 */
function subscriptionMeta(status?: number): { text: string; tone: 'positive' | 'caution' | 'danger' | 'neutral' } {
  if (status === 1) return { text: '生效中', tone: 'positive' }
  if (status === 2) return { text: '已到期', tone: 'danger' }
  if (status === 3) return { text: '已取消', tone: 'neutral' }
  return { text: '待生效', tone: 'caution' }
}

/** 账单状态文案。 */
function billMeta(status: number): { text: string; tone: 'positive' | 'danger' | 'neutral' } {
  if (status === 1) return { text: '已支付', tone: 'positive' }
  if (status === 2) return { text: '已退款', tone: 'danger' }
  return { text: '待支付', tone: 'neutral' }
}

function money(value?: number) {
  return '¥' + Number(value || 0).toFixed(2)
}

/** 加载订阅、席位用量、企业订阅券、账单与发票申请。 */
async function load() {
  const tenantId = tenantStore.activeTenantId
  if (!tenantId) return
  loading.value = true
  try {
    const [pricingData, current, usage, billPage, tenantCoupons, invoicePage] = await Promise.all([
      getSeatPricing(),
      getCurrentSubscription(tenantId),
      getSeatUsage(tenantId),
      getBillPage(tenantId, { pageNo: 1, pageSize: 10 }),
      getTenantCoupons(),
      getInvoiceApplicationPage({ pageNo: 1, pageSize: 100 }),
    ])
    pricing.value = pricingData
    subscription.value = current
    seatUsage.value = usage
    bills.value = billPage.list
    billTotal.value = billPage.total
    coupons.value = tenantCoupons
    if (!tenantCoupons.some((coupon) => coupon.id === form.userCouponId)) form.userCouponId = ''
    invoiceApplications.value = invoicePage.list
    if (pricingData) {
      if (current?.status === 1) {
        form.seats = current.pendingSeats || current.seats
      } else {
        // 默认给出"已用 + 5"的席位建议，避免购买后立即满员
        const suggested = (usage?.usedSeats || 0) + 5
        form.seats = Math.min(pricingData.maxSeats, Math.max(pricingData.minSeats, suggested))
      }
    }
  } finally {
    loading.value = false
  }
}

/** 下单并走模拟支付：创建订单 -> 预支付 -> 模拟回调 -> 订阅生效 -> 刷新账单。 */
async function purchase() {
  if (!pricing.value) {
    ElMessage.warning('席位计价尚未配置')
    return
  }
  if (form.seats < pricing.value.minSeats || form.seats > pricing.value.maxSeats) {
    ElMessage.warning(`席位数需要在 ${pricing.value.minSeats}-${pricing.value.maxSeats} 之间`)
    return
  }
  paying.value = true
  try {
    if (isSeatReduction.value) {
      await ElMessageBox.confirm(
        `席位将于当前订阅到期日 ${subscription.value?.endTime || ''} 调整为 ${form.seats} 席。当前席位保持不变直至到期。`,
        '安排到期降席',
        { type: 'warning', confirmButtonText: '确认安排' },
      )
      await scheduleSeatReduction(form.seats)
      ElMessage.success(`已安排到期后调整为 ${form.seats} 席`)
      await load()
      return
    }

    const orderId = await createSubscriptionOrder({
      seats: form.seats,
      months: form.months,
      userCouponId: form.userCouponId || undefined,
    })
    const prepayResult = await prepay(orderId)
    await mockPayCallback(prepayResult.tradeNo)
    ElMessage.success(isSeatUpgrade.value ? '支付成功，席位已增加' : '支付成功，订阅已生效')
    form.userCouponId = ''
    await load()
  } finally {
    paying.value = false
  }
}

/** 撤销已安排的到期降席。 */
async function cancelSeatReduction() {
  if (!subscription.value) return
  paying.value = true
  try {
    await scheduleSeatReduction(subscription.value.seats)
    ElMessage.success('已取消到期降席安排')
    await load()
  } finally {
    paying.value = false
  }
}

function invoiceForBill(billId: string) {
  return invoicesByBillId.value.get(String(billId))
}

function invoiceStatusText(status: number) {
  if (status === 1) return '已开具'
  if (status === 2) return '已驳回'
  return '处理中'
}

function openInvoiceDialog(bill: Bill) {
  invoiceForm.billId = String(bill.id)
  invoiceForm.invoiceTitle = ''
  invoiceForm.taxNumber = ''
  invoiceDialog.value = true
}

async function submitInvoice() {
  if (!invoiceForm.invoiceTitle.trim()) {
    ElMessage.warning('请填写发票抬头')
    return
  }
  invoiceSubmitting.value = true
  try {
    await applyForInvoice({
      billId: invoiceForm.billId,
      invoiceTitle: invoiceForm.invoiceTitle.trim(),
      taxNumber: invoiceForm.taxNumber.trim() || undefined,
    })
    invoiceDialog.value = false
    ElMessage.success('发票申请已提交')
    await load()
  } finally {
    invoiceSubmitting.value = false
  }
}

/** 企业管理员核销平台生成的兑换码，并显示其关联目标 ID。 */
async function redeemCode() {
  const code = exchangeCode.value.trim()
  if (!code) {
    ElMessage.warning('请输入兑换码')
    return
  }
  redeeming.value = true
  try {
    const targetId = await redeemExchangeCode(code)
    redemptionResult.value = targetId ? `兑换成功，关联目标 ID：${targetId}` : '兑换成功，该兑换码未关联目标 ID'
    exchangeCode.value = ''
    ElMessage.success(redemptionResult.value)
  } finally {
    redeeming.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="flex flex-col gap-10" v-loading="loading">
    <PageHeader title="订阅与席位" description="按员工人数购买席位。启用状态的员工计入席位，席位用完后需继续购买。">
      <template #actions>
        <el-button :icon="RefreshCw" @click="load">刷新</el-button>
      </template>
    </PageHeader>

    <SurfacePanel title="当前订阅">
      <div v-if="subscription" class="flex flex-wrap items-end gap-x-12 gap-y-6">
        <div>
          <p class="text-[13px] text-ink-2">席位数</p>
          <p class="mt-1.5 text-[17px] font-semibold tabular-nums text-ink">{{ subscription.seats }}</p>
        </div>
        <div>
          <p class="text-[13px] text-ink-2">席位用量</p>
          <p class="mt-1.5 text-[17px] font-semibold tabular-nums text-ink">
            已用 {{ seatUsage?.usedSeats || 0 }} / {{ seatUsage?.seats || subscription.seats }}
            <span class="ml-1 text-[13px] font-normal text-ink-3">剩余 {{ seatUsage?.remainingSeats || 0 }}</span>
          </p>
        </div>
        <div>
          <p class="text-[13px] text-ink-2">有效期至</p>
          <p class="mt-1.5 text-[17px] font-semibold tabular-nums text-ink">{{ subscription.endTime || '—' }}</p>
        </div>
        <div>
          <p class="text-[13px] text-ink-2">状态</p>
          <div class="mt-1.5"><StatusBadge :tone="subscriptionMeta(subscription.status).tone">{{ subscriptionMeta(subscription.status).text }}</StatusBadge></div>
        </div>
      </div>
      <div v-if="subscription?.pendingSeats" class="mt-5 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3">
        <p class="text-sm text-amber-900">
          已安排在 {{ subscription.pendingSeatsEffectiveAt || subscription.endTime }} 将席位调整为 {{ subscription.pendingSeats }} 席；到期前仍按 {{ subscription.seats }} 席使用。
        </p>
        <el-button text type="primary" :loading="paying" @click="cancelSeatReduction">取消降席安排</el-button>
      </div>
      <EmptyState v-if="!subscription" title="尚未购买席位" description="按员工人数购买席位后，即可在席位范围内邀请员工。" />
    </SurfacePanel>

    <SurfacePanel title="兑换码" description="输入系统管理员提供的兑换码，核销后查看关联目标 ID。">
      <div class="grid grid-cols-1 items-end gap-3 sm:grid-cols-[1fr_auto]">
        <label class="flex flex-col gap-1.5">
          <span class="text-[13px] text-ink-2">兑换码</span>
          <el-input v-model="exchangeCode" maxlength="32" placeholder="请输入兑换码" @keyup.enter="redeemCode" />
        </label>
        <el-button type="primary" :loading="redeeming" @click="redeemCode">立即兑换</el-button>
      </div>
      <p v-if="redemptionResult" class="mt-3 text-sm text-positive">{{ redemptionResult }}</p>
    </SurfacePanel>

    <SurfacePanel title="订阅与席位调整" description="增加席位按当前订阅剩余时间折算补差价；减少席位在当前订阅到期时生效。">
      <div v-if="pricing" class="rounded-[14px] bg-canvas p-5">
        <div class="grid grid-cols-1 items-end gap-4 md:grid-cols-[180px_180px_1fr]">
          <label class="flex flex-col gap-1.5">
            <span class="text-[13px] text-ink-2">目标席位数</span>
            <el-input-number v-model="form.seats" :min="pricing.minSeats" :max="pricing.maxSeats" :controls="false" class="!w-full" />
          </label>
          <label v-if="!isSeatUpgrade && !isSeatReduction" class="flex flex-col gap-1.5">
            <span class="text-[13px] text-ink-2">购买月数</span>
            <el-input-number v-model="form.months" :min="1" :max="120" :controls="false" class="!w-full" />
          </label>
          <label v-if="coupons.length && !isSeatReduction" class="flex flex-col gap-1.5">
            <span class="text-[13px] text-ink-2">企业学习订阅券</span>
            <el-select v-model="form.userCouponId" clearable placeholder="不使用优惠券" class="!w-full">
              <el-option v-for="coupon in coupons" :key="coupon.id" :label="`${coupon.name} · ${couponBenefit(coupon)}`" :value="coupon.id" />
            </el-select>
          </label>
          <div class="flex items-end justify-between gap-4 md:justify-end">
            <div class="text-right">
              <p class="text-[13px] text-ink-2">{{ isSeatReduction ? '到期调整' : '预计应付' }}</p>
              <p class="mt-1 text-[26px] font-semibold tabular-nums text-accent">{{ money(estimatedAmount) }}</p>
              <p v-if="estimatedDiscount > 0" class="text-xs text-ink-3">原价 {{ money(estimatedSubtotal) }}，订阅券减 {{ money(estimatedDiscount) }}</p>
            </div>
            <el-button type="primary" :icon="ShoppingCart" :loading="paying" @click="purchase">{{ purchaseLabel }}</el-button>
          </div>
        </div>
        <p class="mt-4 text-xs text-ink-3">
          每席每年 {{ money(pricing.unitPricePerYear) }}，可购买 {{ pricing.minSeats }}–{{ pricing.maxSeats }} 个席位。
          当前已用 {{ seatUsage?.usedSeats || 0 }} 席，管理员本人也计入席位。
        </p>
        <p v-if="isSeatUpgrade" class="mt-2 text-xs text-ink-3">本次只补当前订阅到期前增加席位的差价，不改变订阅到期时间。</p>
        <p v-if="isSeatReduction" class="mt-2 text-xs text-ink-3">降席安排不立即收费，到当前订阅到期时生效；席位数不能低于届时在用员工数。</p>
      </div>
      <EmptyState v-else title="暂未配置席位价格" description="请联系平台管理员设置每人每年的席位单价。" />
    </SurfacePanel>

    <SurfacePanel :title="`账单`" :description="`共 ${billTotal} 条`">
      <el-table v-if="bills.length" :data="bills" empty-text="暂无账单">
        <el-table-column prop="createTime" label="时间" width="180">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ row.createTime }}</span></template>
        </el-table-column>
        <el-table-column label="原价" width="130">
          <template #default="{ row }"><span class="tabular-nums text-ink">{{ money(row.amount) }}</span></template>
        </el-table-column>
        <el-table-column label="优惠券减免" width="140">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ money(row.discountAmount) }}</span></template>
        </el-table-column>
        <el-table-column label="积分抵扣" width="130">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ money(row.pointsDeduction) }}</span></template>
        </el-table-column>
        <el-table-column label="实付" width="140">
          <template #default="{ row }"><span class="tabular-nums font-medium text-ink">{{ money(row.payAmount) }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }"><StatusBadge :tone="billMeta(row.status).tone">{{ billMeta(row.status).text }}</StatusBadge></template>
        </el-table-column>
        <el-table-column prop="payTime" label="支付时间" min-width="180">
          <template #default="{ row }"><span class="tabular-nums text-ink-2">{{ row.payTime || '—' }}</span></template>
        </el-table-column>
        <el-table-column label="发票" min-width="180" fixed="right">
          <template #default="{ row }">
            <template v-if="invoiceForBill(String(row.id))">
              <div v-if="invoiceForBill(String(row.id))?.status === 1" class="flex flex-col items-start gap-1">
                <el-link :href="invoiceForBill(String(row.id))?.downloadUrl" target="_blank" rel="noopener noreferrer" type="primary">下载发票</el-link>
                <span class="text-xs text-ink-3">{{ invoiceForBill(String(row.id))?.invoiceNumber }}</span>
              </div>
              <div v-else-if="invoiceForBill(String(row.id))?.status === 0">
                <StatusBadge tone="caution">申请处理中</StatusBadge>
              </div>
              <div v-else class="flex flex-col items-start gap-1">
                <span class="text-xs text-danger">{{ invoiceForBill(String(row.id))?.rejectReason || invoiceStatusText(2) }}</span>
                <el-button v-if="row.status === 1" text type="primary" @click="openInvoiceDialog(row)">重新申请</el-button>
              </div>
            </template>
            <el-button v-else-if="row.status === 1" text type="primary" @click="openInvoiceDialog(row)">申请开票</el-button>
            <span v-else class="text-xs text-ink-3">—</span>
          </template>
        </el-table-column>
      </el-table>
      <EmptyState v-else title="暂无账单" description="完成首次购买后，账单会显示在这里。" />
    </SurfacePanel>

    <el-dialog v-model="invoiceDialog" title="申请发票" width="480px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="发票抬头" required>
          <el-input v-model="invoiceForm.invoiceTitle" maxlength="200" placeholder="请输入企业发票抬头" />
        </el-form-item>
        <el-form-item label="纳税人识别号">
          <el-input v-model="invoiceForm.taxNumber" maxlength="100" placeholder="选填" />
        </el-form-item>
        <p class="text-xs leading-5 text-ink-3">仅已支付账单可申请。平台管理员处理后，可在账单列表下载发票或查看驳回原因。</p>
      </el-form>
      <template #footer>
        <el-button @click="invoiceDialog = false">取消</el-button>
        <el-button type="primary" :loading="invoiceSubmitting" @click="submitInvoice">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>
