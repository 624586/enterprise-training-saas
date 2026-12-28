-- ============================================================
-- 企业入驻申请：企业管理员注册后先提交申请，平台审核通过才建企
-- 可重复执行
-- ============================================================
USE saas_user;

CREATE TABLE IF NOT EXISTS enterprise_application (
  id BIGINT NOT NULL,
  applicant_user_id BIGINT NOT NULL COMMENT '申请人用户ID',
  company_name VARCHAR(100) NOT NULL COMMENT '企业名称',
  company_code VARCHAR(50) NOT NULL COMMENT '企业编码，审核通过后作为租户编码',
  contact_name VARCHAR(50) NOT NULL COMMENT '联系人',
  contact_phone VARCHAR(20) NOT NULL COMMENT '联系电话',
  industry VARCHAR(50) DEFAULT NULL COMMENT '所属行业',
  employee_scale VARCHAR(30) DEFAULT NULL COMMENT '企业规模',
  city VARCHAR(50) DEFAULT NULL COMMENT '所在城市',
  address VARCHAR(200) DEFAULT NULL COMMENT '详细地址',
  social_credit_code VARCHAR(50) DEFAULT NULL COMMENT '统一社会信用代码',
  remark VARCHAR(500) DEFAULT NULL COMMENT '申请备注',
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0待审核 1已通过 2已驳回',
  reject_reason VARCHAR(200) DEFAULT NULL COMMENT '驳回原因',
  tenant_id BIGINT DEFAULT NULL COMMENT '审核通过后关联的租户ID',
  review_by BIGINT DEFAULT NULL COMMENT '审核人用户ID',
  review_time DATETIME DEFAULT NULL COMMENT '审核时间',
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_applicant (applicant_user_id),
  KEY idx_status (status),
  KEY idx_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='企业入驻申请';