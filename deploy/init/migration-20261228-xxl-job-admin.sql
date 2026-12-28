-- XXL-Job 2.4.1 管理端所需表，按上游 tables_xxl_job.sql 的结构复用 saas_platform，不创建新数据库。
-- 只新增调度器表，不写入默认账号或测试任务，不修改既有业务表。
USE saas_platform;

CREATE TABLE IF NOT EXISTS xxl_job_info (
  id INT NOT NULL AUTO_INCREMENT,
  job_group INT NOT NULL COMMENT '执行器主键 ID',
  job_desc VARCHAR(255) NOT NULL,
  add_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  author VARCHAR(64) DEFAULT NULL COMMENT '作者',
  alarm_email VARCHAR(255) DEFAULT NULL COMMENT '报警邮箱',
  schedule_type VARCHAR(50) NOT NULL DEFAULT 'NONE' COMMENT '调度类型',
  schedule_conf VARCHAR(128) DEFAULT NULL COMMENT '调度配置',
  misfire_strategy VARCHAR(50) NOT NULL DEFAULT 'DO_NOTHING' COMMENT '调度过期策略',
  executor_route_strategy VARCHAR(50) DEFAULT NULL COMMENT '执行器路由策略',
  executor_handler VARCHAR(255) DEFAULT NULL COMMENT '执行器任务 handler',
  executor_param VARCHAR(512) DEFAULT NULL COMMENT '执行器任务参数',
  executor_block_strategy VARCHAR(50) DEFAULT NULL COMMENT '阻塞处理策略',
  executor_timeout INT NOT NULL DEFAULT 0 COMMENT '执行超时秒数',
  executor_fail_retry_count INT NOT NULL DEFAULT 0 COMMENT '失败重试次数',
  glue_type VARCHAR(50) NOT NULL COMMENT 'GLUE 类型',
  glue_source MEDIUMTEXT COMMENT 'GLUE 源代码',
  glue_remark VARCHAR(128) DEFAULT NULL COMMENT 'GLUE 备注',
  glue_updatetime DATETIME DEFAULT NULL COMMENT 'GLUE 更新时间',
  child_jobid VARCHAR(255) DEFAULT NULL COMMENT '子任务 ID',
  trigger_status TINYINT NOT NULL DEFAULT 0 COMMENT '调度状态：0 停止，1 运行',
  trigger_last_time BIGINT NOT NULL DEFAULT 0,
  trigger_next_time BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='XXL-Job 任务配置';

CREATE TABLE IF NOT EXISTS xxl_job_log (
  id BIGINT NOT NULL AUTO_INCREMENT,
  job_group INT NOT NULL,
  job_id INT NOT NULL,
  executor_address VARCHAR(255) DEFAULT NULL,
  executor_handler VARCHAR(255) DEFAULT NULL,
  executor_param VARCHAR(512) DEFAULT NULL,
  executor_sharding_param VARCHAR(20) DEFAULT NULL,
  executor_fail_retry_count INT NOT NULL DEFAULT 0,
  trigger_time DATETIME DEFAULT NULL,
  trigger_code INT NOT NULL,
  trigger_msg TEXT,
  handle_time DATETIME DEFAULT NULL,
  handle_code INT NOT NULL,
  handle_msg TEXT,
  alarm_status TINYINT NOT NULL DEFAULT 0 COMMENT '告警状态',
  PRIMARY KEY (id),
  KEY idx_trigger_time (trigger_time),
  KEY idx_handle_code (handle_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='XXL-Job 调度日志';

CREATE TABLE IF NOT EXISTS xxl_job_log_report (
  id INT NOT NULL AUTO_INCREMENT,
  trigger_day DATETIME DEFAULT NULL,
  running_count INT NOT NULL DEFAULT 0,
  suc_count INT NOT NULL DEFAULT 0,
  fail_count INT NOT NULL DEFAULT 0,
  update_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_trigger_day (trigger_day)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='XXL-Job 调度统计';

CREATE TABLE IF NOT EXISTS xxl_job_logglue (
  id INT NOT NULL AUTO_INCREMENT,
  job_id INT NOT NULL,
  glue_type VARCHAR(50) DEFAULT NULL,
  glue_source MEDIUMTEXT,
  glue_remark VARCHAR(128) NOT NULL,
  add_time DATETIME DEFAULT NULL,
  update_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='XXL-Job GLUE 记录';

CREATE TABLE IF NOT EXISTS xxl_job_registry (
  id INT NOT NULL AUTO_INCREMENT,
  registry_group VARCHAR(50) NOT NULL,
  registry_key VARCHAR(255) NOT NULL,
  registry_value VARCHAR(255) NOT NULL,
  update_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_group_key_value (registry_group, registry_key, registry_value)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='XXL-Job 执行器注册';

CREATE TABLE IF NOT EXISTS xxl_job_group (
  id INT NOT NULL AUTO_INCREMENT,
  app_name VARCHAR(64) NOT NULL COMMENT '执行器 appName',
  title VARCHAR(12) NOT NULL COMMENT '执行器名称',
  address_type TINYINT NOT NULL DEFAULT 0 COMMENT '0 自动注册，1 手动录入',
  address_list TEXT COMMENT '执行器地址列表',
  update_time DATETIME DEFAULT NULL,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='XXL-Job 执行器';

CREATE TABLE IF NOT EXISTS xxl_job_user (
  id INT NOT NULL AUTO_INCREMENT,
  username VARCHAR(50) NOT NULL,
  password VARCHAR(50) NOT NULL COMMENT 'XXL-Job 使用 MD5 摘要保存口令',
  role TINYINT NOT NULL COMMENT '0 普通用户，1 管理员',
  permission VARCHAR(255) DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='XXL-Job 管理端账号';

CREATE TABLE IF NOT EXISTS xxl_job_lock (
  lock_name VARCHAR(50) NOT NULL,
  PRIMARY KEY (lock_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='XXL-Job 调度锁';

INSERT IGNORE INTO xxl_job_lock (lock_name) VALUES ('schedule_lock');
