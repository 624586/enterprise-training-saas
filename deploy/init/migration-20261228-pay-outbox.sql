-- 支付与退款回调本地消息表。
-- 只新增 saas_pay.pay_outbox_message，不改动或删除现有业务数据。
USE saas_pay;

CREATE TABLE IF NOT EXISTS pay_outbox_message (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  event_type VARCHAR(32) NOT NULL COMMENT 'PAYMENT_SUCCESS 或 REFUND_APPROVED',
  aggregate_id BIGINT NOT NULL COMMENT '支付记录 ID 或退款申请 ID',
  payload LONGTEXT NOT NULL COMMENT '回调参数 JSON 快照',
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0待投递 1投递中 2已完成',
  attempts INT NOT NULL DEFAULT 0 COMMENT '已领取投递次数',
  next_retry_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  locked_until DATETIME DEFAULT NULL,
  last_error VARCHAR(1000) DEFAULT NULL,
  completed_time DATETIME DEFAULT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_event_aggregate (tenant_id, event_type, aggregate_id),
  KEY idx_status_retry (status, next_retry_time, id),
  KEY idx_status_lock (status, locked_until, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='支付与退款回调本地消息';
