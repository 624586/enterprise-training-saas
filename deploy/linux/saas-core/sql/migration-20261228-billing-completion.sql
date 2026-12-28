-- 计费完善：企业积分订阅券、账单开票、订阅席位升降级。

-- 为旧数据库补齐优惠券减免金额，并从历史订单回填。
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

-- 支持到期后生效的席位减少。
SET @column_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = 'saas_tenant' AND TABLE_NAME = 'subscription' AND COLUMN_NAME = 'pending_seats'
);
SET @ddl := IF(@column_exists = 0,
  'ALTER TABLE saas_tenant.subscription ADD COLUMN pending_seats INT DEFAULT NULL COMMENT ''当前订阅到期后生效的席位数'' AFTER seats',
  'SELECT 1');
PREPARE pending_seats_stmt FROM @ddl;
EXECUTE pending_seats_stmt;
DEALLOCATE PREPARE pending_seats_stmt;

SET @column_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = 'saas_tenant' AND TABLE_NAME = 'subscription' AND COLUMN_NAME = 'pending_seats_effective_at'
);
SET @ddl := IF(@column_exists = 0,
  'ALTER TABLE saas_tenant.subscription ADD COLUMN pending_seats_effective_at DATETIME DEFAULT NULL COMMENT ''席位调整生效时间'' AFTER pending_seats',
  'SELECT 1');
PREPARE pending_seats_effective_stmt FROM @ddl;
EXECUTE pending_seats_effective_stmt;
DEALLOCATE PREPARE pending_seats_effective_stmt;

-- 标记增席订单并保留原席位数，供支付后变更与退款回滚。
SET @column_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = 'saas_trade' AND TABLE_NAME = 'order' AND COLUMN_NAME = 'change_type'
);
SET @ddl := IF(@column_exists = 0,
  'ALTER TABLE saas_trade.`order` ADD COLUMN change_type TINYINT NOT NULL DEFAULT 0 COMMENT ''0购买/续费 1增加席位'' AFTER months',
  'SELECT 1');
PREPARE order_change_type_stmt FROM @ddl;
EXECUTE order_change_type_stmt;
DEALLOCATE PREPARE order_change_type_stmt;

SET @column_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = 'saas_trade' AND TABLE_NAME = 'order' AND COLUMN_NAME = 'subscription_id'
);
SET @ddl := IF(@column_exists = 0,
  'ALTER TABLE saas_trade.`order` ADD COLUMN subscription_id BIGINT DEFAULT NULL COMMENT ''增席所关联的当前订阅'' AFTER change_type',
  'SELECT 1');
PREPARE order_subscription_id_stmt FROM @ddl;
EXECUTE order_subscription_id_stmt;
DEALLOCATE PREPARE order_subscription_id_stmt;

SET @column_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = 'saas_trade' AND TABLE_NAME = 'order' AND COLUMN_NAME = 'previous_seats'
);
SET @ddl := IF(@column_exists = 0,
  'ALTER TABLE saas_trade.`order` ADD COLUMN previous_seats INT DEFAULT NULL COMMENT ''增席前席位数，用于退款回滚'' AFTER subscription_id',
  'SELECT 1');
PREPARE order_previous_seats_stmt FROM @ddl;
EXECUTE order_previous_seats_stmt;
DEALLOCATE PREPARE order_previous_seats_stmt;

-- 企业共享券没有单个 user_id，由当前企业管理员在订阅下单时使用。
ALTER TABLE saas_promotion.user_coupon MODIFY COLUMN user_id BIGINT DEFAULT NULL COMMENT '为空表示企业共享订阅券';

CREATE TABLE IF NOT EXISTS saas_promotion.points_coupon_reward (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  points_threshold INT NOT NULL,
  coupon_id BIGINT NOT NULL,
  user_coupon_id BIGINT NOT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_points_threshold (tenant_id, points_threshold)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='企业积分订阅券档位领取记录';

CREATE TABLE IF NOT EXISTS saas_tenant.invoice_application (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  bill_id BIGINT NOT NULL,
  applicant_id BIGINT NOT NULL,
  invoice_title VARCHAR(200) NOT NULL,
  tax_number VARCHAR(100) DEFAULT NULL,
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0待处理 1已开具 2已驳回',
  invoice_number VARCHAR(100) DEFAULT NULL,
  download_url VARCHAR(1000) DEFAULT NULL,
  reject_reason VARCHAR(500) DEFAULT NULL,
  applied_time DATETIME DEFAULT NULL,
  handled_time DATETIME DEFAULT NULL,
  handled_by BIGINT DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_tenant_bill (tenant_id, bill_id),
  KEY idx_status_time (status, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='企业账单发票申请';
