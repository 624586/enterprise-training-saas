import { request } from './http'
import type { Bill, InvoiceApplication, PageDTO, PageQuery, SeatPricing, SeatUsage, SubscriptionInfo, TenantCoupon } from './types'

// 订阅与席位：套餐、当前订阅、下单、模拟支付、账单


/** 席位计价规则：每人每年单价与席位区间。 */
export function getSeatPricing() {
  return request<SeatPricing>({ url: '/ts/subscriptions/seat-pricing', method: 'get' })
}

/** 企业当前生效订阅。 */
export function getCurrentSubscription(tenantId: string) {
  return request<SubscriptionInfo | null>({ url: '/ts/subscriptions/current', method: 'get', params: { tenantId } })
}

/** 企业席位用量：已购、已用与剩余。 */
export function getSeatUsage(tenantId: string) {
  return request<SeatUsage>({ url: '/ts/subscriptions/seat-usage', method: 'get', params: { tenantId } })
}

/** 企业账单分页。 */
export function getBillPage(tenantId: string, params: PageQuery) {
  return request<PageDTO<Bill>>({ url: '/ts/subscriptions/bills/page', method: 'get', params: { tenantId, ...params } })
}

/** 当前企业尚未使用的共享订阅券。 */
export function getTenantCoupons() {
  return request<TenantCoupon[]>({ url: '/prs/coupons/tenant', method: 'get' })
}

/** 安排当前订阅到期时减少席位；传入当前席位数用于撤销降席安排。 */
export function scheduleSeatReduction(seats: number) {
  return request<SubscriptionInfo>({ url: '/ts/subscriptions/seat-reduction', method: 'post', data: { seats } })
}

/** 企业发票申请列表。 */
export function getInvoiceApplicationPage(params: PageQuery) {
  return request<PageDTO<InvoiceApplication>>({ url: '/ts/subscriptions/invoices/page', method: 'get', params })
}

/** 为已支付账单申请发票。 */
export function applyForInvoice(data: { billId: string; invoiceTitle: string; taxNumber?: string }) {
  return request<InvoiceApplication>({ url: '/ts/subscriptions/invoices', method: 'post', data })
}

/** 创建订阅订单。 */
export function createSubscriptionOrder(data: { seats: number; months: number; userCouponId?: string }) {
  return request<string>({ url: '/trs/orders', method: 'post', data })
}

/** 预支付，返回交易号。 */
export function prepay(orderId: string) {
  return request<{ orderId: string; amount: number; tradeNo: string; status: number }>({
    url: '/ps/pay/prepay',
    method: 'post',
    data: { orderId, channel: 'mock' },
  })
}

/** 模拟支付回调，使订单完成、订阅生效并生成账单。 */
export function mockPayCallback(tradeNo: string) {
  return request<unknown>({ url: '/ps/pay/mock/callback', method: 'post', data: { tradeNo } })
}
