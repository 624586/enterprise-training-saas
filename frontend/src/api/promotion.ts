import { request } from './http'

// 企业管理员核销平台生成的兑换码

/** 核销兑换码，返回目标 ID。 */
export function redeemExchangeCode(code: string) {
  return request<string | null>({ url: '/prs/exchange-codes/redeem', method: 'post', data: { code } })
}
