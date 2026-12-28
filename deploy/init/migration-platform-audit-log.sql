-- 平台关键操作审计：记录执行人、动作、对象、企业范围和结果。
USE saas_platform;

CREATE TABLE IF NOT EXISTS platform_audit_log (
  id BIGINT NOT NULL,
  tenant_id BIGINT DEFAULT NULL COMMENT '被操作企业，平台级操作为空',
  operator_id BIGINT NOT NULL COMMENT '操作人用户 ID',
  operator_role VARCHAR(32) NOT NULL COMMENT '操作人平台角色',
  action VARCHAR(100) NOT NULL COMMENT '操作编码',
  resource_type VARCHAR(64) NOT NULL COMMENT '操作对象类型',
  resource_id VARCHAR(128) DEFAULT NULL COMMENT '操作对象 ID',
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0处理中 1成功 2失败',
  summary VARCHAR(500) DEFAULT NULL COMMENT '不含敏感正文的操作摘要',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_tenant_create (tenant_id, create_time),
  KEY idx_operator_create (operator_id, create_time),
  KEY idx_action_create (action, create_time),
  KEY idx_resource (resource_type, resource_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='平台关键操作审计记录';
