-- 计费扩展字段（幂等迁移）
-- order 位于 saas_trade，bill 位于 saas_tenant。
USE saas_trade;
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA='saas_trade' AND TABLE_NAME='order' AND COLUMN_NAME='plan_id')=0,
  'ALTER TABLE `order` ADD COLUMN plan_id BIGINT DEFAULT NULL COMMENT ''购买套餐'' AFTER user_id', 'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA='saas_trade' AND TABLE_NAME='order' AND COLUMN_NAME='seats')=0,
  'ALTER TABLE `order` ADD COLUMN seats INT NOT NULL DEFAULT 0 COMMENT ''购买席位数'' AFTER plan_id', 'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA='saas_trade' AND TABLE_NAME='order' AND COLUMN_NAME='months')=0,
  'ALTER TABLE `order` ADD COLUMN months INT NOT NULL DEFAULT 12 COMMENT ''购买月数'' AFTER seats', 'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA='saas_trade' AND TABLE_NAME='order' AND COLUMN_NAME='user_coupon_id')=0,
  'ALTER TABLE `order` ADD COLUMN user_coupon_id BIGINT DEFAULT NULL COMMENT ''使用的用户优惠券'' AFTER months', 'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

USE saas_tenant;
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA='saas_tenant' AND TABLE_NAME='bill' AND COLUMN_NAME='order_id')=0,
  'ALTER TABLE bill ADD COLUMN order_id BIGINT DEFAULT NULL COMMENT ''关联订单'' AFTER tenant_id', 'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;