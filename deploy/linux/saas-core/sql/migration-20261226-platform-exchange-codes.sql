-- 平台兑换码增加兑换企业记录。
ALTER TABLE saas_promotion.exchange_code
  ADD COLUMN used_tenant_id BIGINT DEFAULT NULL COMMENT '兑换企业ID' AFTER used_time;

-- 迁移历史租户兑换码的核销企业，避免旧记录丢失来源信息。
UPDATE saas_promotion.exchange_code
SET used_tenant_id = tenant_id
WHERE status = 1 AND tenant_id <> 0 AND used_tenant_id IS NULL;
