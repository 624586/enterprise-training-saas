-- 为订阅账单记录优惠券减免，并从订单回填历史金额。
SET @column_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = 'saas_tenant' AND TABLE_NAME = 'bill' AND COLUMN_NAME = 'discount_amount'
);
SET @ddl := IF(@column_exists = 0,
  'ALTER TABLE saas_tenant.bill ADD COLUMN discount_amount DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT ''优惠券减免'' AFTER amount',
  'SELECT 1');
PREPARE bill_discount_stmt FROM @ddl;
EXECUTE bill_discount_stmt;
DEALLOCATE PREPARE bill_discount_stmt;

UPDATE saas_tenant.bill b
INNER JOIN saas_trade.`order` o ON o.id = b.order_id
SET b.discount_amount = COALESCE(o.discount_amount, 0)
WHERE b.discount_amount = 0 AND COALESCE(o.discount_amount, 0) > 0;
