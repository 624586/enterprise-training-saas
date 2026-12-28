-- ============================================================
-- 企业员工培训 SaaS 平台 — 数据库初始化脚本
-- 约定：id 雪花ID(bigint)；tenant_id 租户隔离；deleted 逻辑删除
-- ============================================================

-- ========== 1. 租户/平台 ==========
CREATE DATABASE IF NOT EXISTS saas_tenant DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE saas_tenant;

CREATE TABLE IF NOT EXISTS tenant (
  id BIGINT NOT NULL,
  name VARCHAR(100) NOT NULL COMMENT '企业名称',
  code VARCHAR(50) NOT NULL COMMENT '企业编码/子域',
  logo VARCHAR(255) DEFAULT NULL,
  domain VARCHAR(100) DEFAULT NULL,
  contact_name VARCHAR(50) DEFAULT NULL,
  contact_phone VARCHAR(20) DEFAULT NULL,
  status TINYINT NOT NULL DEFAULT 1 COMMENT '0试用 1正常 2欠费 3停用',
  expire_time DATETIME DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='企业租户';

CREATE TABLE IF NOT EXISTS tenant_config (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  config_key VARCHAR(100) NOT NULL,
  config_value VARCHAR(1000) DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_key (tenant_id, config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户配置';

CREATE TABLE IF NOT EXISTS invite_code (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  code VARCHAR(32) NOT NULL COMMENT '邀请码',
  department_id BIGINT DEFAULT NULL,
  role_id BIGINT DEFAULT NULL,
  max_times INT NOT NULL DEFAULT 0 COMMENT '0=不限',
  used_times INT NOT NULL DEFAULT 0,
  expire_time DATETIME DEFAULT NULL,
  status TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  create_by BIGINT DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_code (code),
  KEY idx_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='企业邀请码';

CREATE TABLE IF NOT EXISTS plan (
  id BIGINT NOT NULL,
  name VARCHAR(50) NOT NULL,
  min_seats INT NOT NULL,
  max_seats INT NOT NULL,
  price DECIMAL(10,2) NOT NULL DEFAULT 0,
  months INT NOT NULL DEFAULT 12,
  features VARCHAR(1000) DEFAULT NULL,
  status TINYINT NOT NULL DEFAULT 1,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订阅套餐';

CREATE TABLE IF NOT EXISTS subscription (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  plan_id BIGINT NOT NULL,
  seats INT NOT NULL DEFAULT 0,
  pending_seats INT DEFAULT NULL COMMENT '当前订阅到期后生效的席位数',
  pending_seats_effective_at DATETIME DEFAULT NULL COMMENT '席位调整生效时间',
  start_time DATETIME DEFAULT NULL,
  end_time DATETIME DEFAULT NULL,
  status TINYINT NOT NULL DEFAULT 1 COMMENT '0待生效 1生效 2到期 3取消',
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订阅';

CREATE TABLE IF NOT EXISTS bill (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  order_id BIGINT DEFAULT NULL,
  subscription_id BIGINT DEFAULT NULL,
  amount DECIMAL(10,2) NOT NULL DEFAULT 0,
  discount_amount DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '优惠券减免',
  points_deduction DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '积分抵扣',
  pay_amount DECIMAL(10,2) NOT NULL DEFAULT 0,
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0未支付 1已支付 2已退款',
  pay_time DATETIME DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='账单';

CREATE TABLE IF NOT EXISTS invoice_application (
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

CREATE TABLE IF NOT EXISTS seat_usage (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  used_seats INT NOT NULL DEFAULT 0,
  update_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='席位用量';

-- ========== 2. 用户/组织 ==========
CREATE DATABASE IF NOT EXISTS saas_user DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE saas_user;

CREATE TABLE IF NOT EXISTS `user` (
  id BIGINT NOT NULL,
  phone VARCHAR(20) DEFAULT NULL,
  username VARCHAR(50) DEFAULT NULL,
  password VARCHAR(100) DEFAULT NULL,
  name VARCHAR(50) DEFAULT NULL,
  icon VARCHAR(255) DEFAULT NULL,
  gender TINYINT DEFAULT 0,
  status TINYINT NOT NULL DEFAULT 1,
  platform_role VARCHAR(32) NOT NULL DEFAULT 'NONE' COMMENT 'NONE/PLATFORM_OPS/PLATFORM_ADMIN',
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_phone (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户';

CREATE TABLE IF NOT EXISTS department (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  parent_id BIGINT NOT NULL DEFAULT 0,
  name VARCHAR(100) NOT NULL,
  sort INT NOT NULL DEFAULT 0,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='部门';

CREATE TABLE IF NOT EXISTS member (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  department_id BIGINT DEFAULT NULL,
  role_id BIGINT DEFAULT NULL,
  employee_no VARCHAR(50) DEFAULT NULL,
  status TINYINT NOT NULL DEFAULT 1,
  join_time DATETIME DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_user (tenant_id, user_id),
  KEY idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='企业成员';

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

-- ========== 3. 权限 ==========
CREATE DATABASE IF NOT EXISTS saas_auth DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE saas_auth;

CREATE TABLE IF NOT EXISTS role (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL DEFAULT 0,
  name VARCHAR(50) NOT NULL,
  code VARCHAR(50) NOT NULL,
  description VARCHAR(255) DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色';

CREATE TABLE IF NOT EXISTS permission (
  id BIGINT NOT NULL,
  parent_id BIGINT NOT NULL DEFAULT 0,
  name VARCHAR(50) NOT NULL,
  type TINYINT NOT NULL DEFAULT 1 COMMENT '1菜单 2按钮 3接口',
  path VARCHAR(255) DEFAULT NULL,
  method VARCHAR(10) DEFAULT NULL,
  sort INT NOT NULL DEFAULT 0,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='权限';

CREATE TABLE IF NOT EXISTS role_permission (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL DEFAULT 0,
  role_id BIGINT NOT NULL,
  permission_id BIGINT NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_perm (role_id, permission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色权限';

CREATE TABLE IF NOT EXISTS login_record (
  id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  tenant_id BIGINT DEFAULT NULL,
  login_time DATETIME DEFAULT NULL,
  ip VARCHAR(50) DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='登录记录';

-- ========== 4. 内容/课程 ==========
CREATE DATABASE IF NOT EXISTS saas_course DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE saas_course;

CREATE TABLE IF NOT EXISTS course (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  name VARCHAR(200) NOT NULL,
  cover_url VARCHAR(255) DEFAULT NULL,
  intro TEXT,
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0草稿 1待审核 2已上架 3已下架',
  create_by BIGINT DEFAULT NULL,
  publish_time DATETIME DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课程';

CREATE TABLE IF NOT EXISTS chapter (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  course_id BIGINT NOT NULL,
  name VARCHAR(200) NOT NULL,
  sort INT NOT NULL DEFAULT 0,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_course (course_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='章节';

CREATE TABLE IF NOT EXISTS section (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  course_id BIGINT NOT NULL,
  chapter_id BIGINT NOT NULL,
  name VARCHAR(200) NOT NULL,
  type TINYINT NOT NULL DEFAULT 1 COMMENT '1视频 2考试',
  video_url VARCHAR(500) DEFAULT NULL,
  duration INT NOT NULL DEFAULT 0 COMMENT '秒',
  sort INT NOT NULL DEFAULT 0,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_chapter (chapter_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='小节';

CREATE TABLE IF NOT EXISTS material (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  name VARCHAR(200) NOT NULL,
  url VARCHAR(500) NOT NULL,
  type VARCHAR(50) DEFAULT NULL,
  size BIGINT DEFAULT 0,
  create_by BIGINT DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='素材/课件';

CREATE TABLE IF NOT EXISTS knowledge_point (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  course_id BIGINT DEFAULT NULL,
  section_id BIGINT DEFAULT NULL,
  name VARCHAR(200) NOT NULL,
  content TEXT,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_section (section_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识点';

-- ========== 5. 学习/成长 ==========
CREATE DATABASE IF NOT EXISTS saas_learning DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE saas_learning;

CREATE TABLE IF NOT EXISTS lesson (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  employee_id BIGINT NOT NULL,
  course_id BIGINT NOT NULL,
  source TINYINT NOT NULL DEFAULT 1 COMMENT '1指派 2推送 3自主',
  push_task_id BIGINT DEFAULT NULL,
  deadline DATETIME DEFAULT NULL,
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0未开始 1学习中 2已完成 3已过期',
  latest_section_id BIGINT DEFAULT NULL,
  latest_learn_time DATETIME DEFAULT NULL,
  learned_sections INT NOT NULL DEFAULT 0,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_emp_course (tenant_id, employee_id, course_id),
  KEY idx_emp (employee_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='指派/我的课表';

CREATE TABLE IF NOT EXISTS learning_record (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  lesson_id BIGINT NOT NULL,
  employee_id BIGINT NOT NULL,
  section_id BIGINT NOT NULL,
  moment INT NOT NULL DEFAULT 0,
  duration INT NOT NULL DEFAULT 0,
  finished TINYINT NOT NULL DEFAULT 0,
  finish_time DATETIME DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_lesson_section (lesson_id, section_id),
  KEY idx_emp (employee_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学习记录';

CREATE TABLE IF NOT EXISTS learning_time (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  employee_id BIGINT NOT NULL,
  stat_date DATE NOT NULL,
  duration INT NOT NULL DEFAULT 0,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_emp_date (tenant_id, employee_id, stat_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学习时长统计';

CREATE TABLE IF NOT EXISTS note (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  section_id BIGINT NOT NULL,
  content TEXT,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='笔记';

CREATE TABLE IF NOT EXISTS qna (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  course_id BIGINT DEFAULT NULL,
  section_id BIGINT DEFAULT NULL,
  user_id BIGINT NOT NULL,
  content TEXT NOT NULL,
  answer TEXT,
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0待回答 1已回答',
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_section (section_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='问答';

CREATE TABLE IF NOT EXISTS points_record (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  type TINYINT NOT NULL,
  source_id BIGINT DEFAULT NULL COMMENT '来源课表项ID；同一课表项只计一次',
  points INT NOT NULL DEFAULT 0,
  description VARCHAR(255) DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_user (user_id),
  KEY idx_tenant_time (tenant_id, create_time),
  KEY idx_tenant_type (tenant_id, type),
  UNIQUE KEY uk_tenant_user_type_source (tenant_id, user_id, type, source_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='积分流水';

CREATE TABLE IF NOT EXISTS task (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  name VARCHAR(100) NOT NULL,
  type TINYINT NOT NULL DEFAULT 1 COMMENT '1每日 2每周',
  target INT NOT NULL DEFAULT 1,
  reward_points INT NOT NULL DEFAULT 0,
  status TINYINT NOT NULL DEFAULT 1,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学习任务';

CREATE TABLE IF NOT EXISTS task_record (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  task_id BIGINT NOT NULL,
  stat_date DATE NOT NULL,
  progress INT NOT NULL DEFAULT 0,
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0未完成 1已完成',
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_task_date (tenant_id, user_id, task_id, stat_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='任务记录';

CREATE TABLE IF NOT EXISTS medal (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  name VARCHAR(100) NOT NULL,
  icon VARCHAR(255) DEFAULT NULL,
  `condition` VARCHAR(500) DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='勋章';

CREATE TABLE IF NOT EXISTS user_medal (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  medal_id BIGINT NOT NULL,
  obtain_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_medal (tenant_id, user_id, medal_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户勋章';

-- ========== 6. 测评 ==========
CREATE DATABASE IF NOT EXISTS saas_exam DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE saas_exam;

CREATE TABLE IF NOT EXISTS question (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  name TEXT NOT NULL,
  type TINYINT NOT NULL COMMENT '1单选 2多选 3不定项 4判断 5主观',
  difficulty TINYINT NOT NULL DEFAULT 1,
  score INT NOT NULL DEFAULT 0,
  create_by BIGINT DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题目';

CREATE TABLE IF NOT EXISTS question_detail (
  id BIGINT NOT NULL,
  options JSON,
  answer VARCHAR(255) DEFAULT NULL,
  analysis TEXT,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题目详情';

CREATE TABLE IF NOT EXISTS exam (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  course_id BIGINT DEFAULT NULL,
  section_id BIGINT DEFAULT NULL,
  name VARCHAR(200) DEFAULT NULL,
  type TINYINT NOT NULL DEFAULT 1 COMMENT '1练习 2考试',
  total_score INT NOT NULL DEFAULT 0,
  duration INT NOT NULL DEFAULT 0 COMMENT '秒，0不限',
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_section (section_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='考试/练习';

CREATE TABLE IF NOT EXISTS exam_record (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  exam_id BIGINT NOT NULL,
  employee_id BIGINT NOT NULL,
  score INT NOT NULL DEFAULT 0,
  total_score INT NOT NULL DEFAULT 0,
  duration INT NOT NULL DEFAULT 0,
  commit_time DATETIME DEFAULT NULL,
  status TINYINT NOT NULL DEFAULT 0,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_emp (employee_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='考试记录';

CREATE TABLE IF NOT EXISTS exam_record_detail (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  exam_record_id BIGINT NOT NULL,
  question_id BIGINT NOT NULL,
  answer VARCHAR(500) DEFAULT NULL,
  correct TINYINT NOT NULL DEFAULT 0,
  score INT NOT NULL DEFAULT 0,
  create_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_record (exam_record_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='考试明细';

CREATE TABLE IF NOT EXISTS certificate (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  employee_id BIGINT NOT NULL,
  exam_record_id BIGINT DEFAULT NULL,
  name VARCHAR(200) DEFAULT NULL,
  url VARCHAR(500) DEFAULT NULL,
  issue_time DATETIME DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_emp (employee_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='证书';

-- ========== 7. 交易 ==========
CREATE DATABASE IF NOT EXISTS saas_trade DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE saas_trade;

CREATE TABLE IF NOT EXISTS `order` (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  plan_id BIGINT DEFAULT NULL COMMENT '购买套餐',
  seats INT NOT NULL DEFAULT 0 COMMENT '购买席位数',
  months INT NOT NULL DEFAULT 12 COMMENT '购买月数',
  change_type TINYINT NOT NULL DEFAULT 0 COMMENT '0购买/续费 1增加席位',
  subscription_id BIGINT DEFAULT NULL COMMENT '增席所关联的当前订阅',
  previous_seats INT DEFAULT NULL COMMENT '增席前席位数，用于退款回滚',
  user_coupon_id BIGINT DEFAULT NULL COMMENT '使用的用户优惠券',
  total_amount DECIMAL(10,2) NOT NULL DEFAULT 0,
  discount_amount DECIMAL(10,2) NOT NULL DEFAULT 0,
  real_amount DECIMAL(10,2) NOT NULL DEFAULT 0,
  status TINYINT NOT NULL DEFAULT 1 COMMENT '1待支付 2已支付 3已取消 4已完成 5已退款',
  pay_time DATETIME DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单';

CREATE TABLE IF NOT EXISTS order_detail (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  order_id BIGINT NOT NULL,
  item_type VARCHAR(50) DEFAULT NULL,
  item_id BIGINT DEFAULT NULL,
  item_name VARCHAR(200) DEFAULT NULL,
  price DECIMAL(10,2) NOT NULL DEFAULT 0,
  create_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_order (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单明细';

-- ========== 8. 支付 ==========
CREATE DATABASE IF NOT EXISTS saas_pay DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE saas_pay;

CREATE TABLE IF NOT EXISTS pay_record (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  order_id BIGINT NOT NULL,
  amount DECIMAL(10,2) NOT NULL DEFAULT 0,
  channel VARCHAR(20) NOT NULL DEFAULT 'mock',
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0待支付 1成功 2失败',
  trade_no VARCHAR(64) DEFAULT NULL,
  pay_time DATETIME DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_order (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='支付记录';

CREATE TABLE IF NOT EXISTS refund (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  order_id BIGINT NOT NULL,
  amount DECIMAL(10,2) NOT NULL DEFAULT 0,
  reason VARCHAR(255) DEFAULT NULL,
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0申请 1同意 2拒绝 3完成',
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_order (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='退款';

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

-- ========== 9. 营销 ==========
CREATE DATABASE IF NOT EXISTS saas_promotion DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE saas_promotion;

CREATE TABLE IF NOT EXISTS coupon (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  name VARCHAR(100) NOT NULL,
  type TINYINT NOT NULL DEFAULT 1 COMMENT '1满减 2折扣',
  discount DECIMAL(10,2) NOT NULL DEFAULT 0,
  threshold DECIMAL(10,2) NOT NULL DEFAULT 0,
  total_num INT NOT NULL DEFAULT 0,
  issued_num INT NOT NULL DEFAULT 0,
  per_limit INT NOT NULL DEFAULT 1,
  begin_time DATETIME DEFAULT NULL,
  end_time DATETIME DEFAULT NULL,
  status TINYINT NOT NULL DEFAULT 1,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='优惠券';

CREATE TABLE IF NOT EXISTS user_coupon (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  user_id BIGINT DEFAULT NULL COMMENT '为空表示企业共享订阅券',
  coupon_id BIGINT NOT NULL,
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0未使用 1已使用 2已过期',
  used_time DATETIME DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户优惠券';

CREATE TABLE IF NOT EXISTS points_coupon_reward (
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

CREATE TABLE IF NOT EXISTS exchange_code (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL COMMENT '0为平台发行码，非0保留历史租户发行码',
  code VARCHAR(32) NOT NULL,
  target_id BIGINT DEFAULT NULL,
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0未使用 1已使用',
  used_time DATETIME DEFAULT NULL,
  used_tenant_id BIGINT DEFAULT NULL COMMENT '兑换企业ID',
  expire_time DATETIME DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='兑换码';

-- ========== 10. 消息 ==========
CREATE DATABASE IF NOT EXISTS saas_message DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE saas_message;

CREATE TABLE IF NOT EXISTS message (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  title VARCHAR(200) DEFAULT NULL,
  content TEXT,
  type TINYINT NOT NULL DEFAULT 1,
  read_flag TINYINT NOT NULL DEFAULT 0,
  create_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_user (tenant_id, user_id, read_flag)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内信';

CREATE TABLE IF NOT EXISTS notice (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL DEFAULT 0 COMMENT '0=平台公告',
  title VARCHAR(200) NOT NULL,
  content TEXT,
  target_type TINYINT NOT NULL DEFAULT 1 COMMENT '1全部 2指定',
  create_by BIGINT DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='公告';

CREATE TABLE IF NOT EXISTS sms_record (
  id BIGINT NOT NULL,
  tenant_id BIGINT DEFAULT NULL,
  phone VARCHAR(20) NOT NULL,
  template VARCHAR(50) DEFAULT NULL,
  params VARCHAR(500) DEFAULT NULL,
  status TINYINT NOT NULL DEFAULT 0,
  create_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_phone (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='短信记录';

-- ========== 11. 互动 ==========
CREATE DATABASE IF NOT EXISTS saas_remark DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE saas_remark;

CREATE TABLE IF NOT EXISTS comment (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  biz_type VARCHAR(50) NOT NULL,
  biz_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  parent_id BIGINT NOT NULL DEFAULT 0,
  content VARCHAR(1000) NOT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_biz (tenant_id, biz_type, biz_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评论';

CREATE TABLE IF NOT EXISTS liked_record (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  biz_type VARCHAR(50) NOT NULL,
  biz_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  create_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_like (tenant_id, biz_type, biz_id, user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='点赞';

CREATE TABLE IF NOT EXISTS report (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  biz_type VARCHAR(50) NOT NULL,
  biz_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  reason VARCHAR(255) DEFAULT NULL,
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0待处理 1已处理 2驳回',
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='举报';

CREATE TABLE IF NOT EXISTS private_message (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  from_user_id BIGINT NOT NULL,
  to_user_id BIGINT NOT NULL,
  content VARCHAR(1000) NOT NULL,
  read_flag TINYINT NOT NULL DEFAULT 0,
  create_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_to (tenant_id, to_user_id, read_flag)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='私信';

-- ========== 12. 媒体 ==========
CREATE DATABASE IF NOT EXISTS saas_media DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE saas_media;

CREATE TABLE IF NOT EXISTS media (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  name VARCHAR(200) DEFAULT NULL,
  url VARCHAR(500) NOT NULL,
  type VARCHAR(50) DEFAULT NULL,
  size BIGINT DEFAULT 0,
  duration INT DEFAULT 0,
  create_by BIGINT DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='媒体/文件';

-- ========== 13. 推送中心 ==========
CREATE DATABASE IF NOT EXISTS saas_push DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE saas_push;

CREATE TABLE IF NOT EXISTS push_task (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  title VARCHAR(200) NOT NULL,
  content_type TINYINT NOT NULL DEFAULT 1 COMMENT '1课程 2考试 3通知',
  target_type TINYINT NOT NULL DEFAULT 1 COMMENT '1全员 2部门 3名单',
  target_value TEXT,
  course_id BIGINT DEFAULT NULL,
  exam_id BIGINT DEFAULT NULL,
  deadline DATETIME DEFAULT NULL,
  required TINYINT NOT NULL DEFAULT 1,
  total INT NOT NULL DEFAULT 0,
  success INT NOT NULL DEFAULT 0,
  fail INT NOT NULL DEFAULT 0,
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0待执行 1执行中 2完成 3失败 4已撤回',
  create_by BIGINT DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='推送任务';

CREATE TABLE IF NOT EXISTS push_task_detail (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  push_task_id BIGINT NOT NULL,
  employee_id BIGINT NOT NULL,
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0待处理 1成功 2失败',
  error_msg VARCHAR(500) DEFAULT NULL,
  create_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_task_emp (push_task_id, employee_id),
  KEY idx_task (push_task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='推送明细';

-- ========== 14. 数据统计（按需） ==========
CREATE DATABASE IF NOT EXISTS saas_data DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE saas_data;

CREATE TABLE IF NOT EXISTS daily_stat (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  stat_date DATE NOT NULL,
  active_users INT DEFAULT 0,
  learn_duration INT DEFAULT 0,
  finished_sections INT DEFAULT 0,
  exam_pass_num INT DEFAULT 0,
  create_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_date (tenant_id, stat_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='每日统计';

-- ========== 15. 平台运营 ==========
CREATE DATABASE IF NOT EXISTS saas_platform DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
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
