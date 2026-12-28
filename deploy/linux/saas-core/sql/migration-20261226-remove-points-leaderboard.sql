-- 积分改为完成课表项后计 1 分；移除员工个人积分入口和赛季排行榜。
-- 历史积分流水保留，新规则只汇总 type=5 的课表项完成流水。
SET NAMES utf8mb4;

SET @column_exists := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = 'saas_learning' AND TABLE_NAME = 'points_record' AND COLUMN_NAME = 'source_id'
);
SET @ddl := IF(@column_exists = 0,
    'ALTER TABLE saas_learning.points_record ADD COLUMN source_id BIGINT DEFAULT NULL COMMENT ''来源课表项ID；同一课表项只计一次'' AFTER type',
    'SELECT 1');
PREPARE points_source_column_stmt FROM @ddl;
EXECUTE points_source_column_stmt;
DEALLOCATE PREPARE points_source_column_stmt;

SET @index_exists := (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = 'saas_learning' AND TABLE_NAME = 'points_record' AND INDEX_NAME = 'uk_tenant_user_type_source'
);
SET @ddl := IF(@index_exists = 0,
    'ALTER TABLE saas_learning.points_record ADD UNIQUE KEY uk_tenant_user_type_source (tenant_id, user_id, type, source_id)',
    'SELECT 1');
PREPARE points_source_index_stmt FROM @ddl;
EXECUTE points_source_index_stmt;
DEALLOCATE PREPARE points_source_index_stmt;

SET @index_exists := (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = 'saas_learning' AND TABLE_NAME = 'points_record' AND INDEX_NAME = 'idx_tenant_type'
);
SET @ddl := IF(@index_exists = 0,
    'ALTER TABLE saas_learning.points_record ADD KEY idx_tenant_type (tenant_id, type)',
    'SELECT 1');
PREPARE points_type_index_stmt FROM @ddl;
EXECUTE points_type_index_stmt;
DEALLOCATE PREPARE points_type_index_stmt;

-- 将已完成的课表项按新规则补记 1 分；唯一来源索引使脚本可重复执行。
INSERT IGNORE INTO saas_learning.points_record
    (id, tenant_id, user_id, type, source_id, points, description, create_time)
SELECT UUID_SHORT(), lesson.tenant_id, lesson.employee_id, 5, lesson.id, 1,
       '历史已完成学习任务', COALESCE(lesson.update_time, lesson.create_time, NOW())
FROM saas_learning.lesson AS lesson
WHERE lesson.status = 2 AND lesson.deleted = 0;

DROP TABLE IF EXISTS saas_learning.points_board;
DROP TABLE IF EXISTS saas_learning.points_board_season;
DROP TABLE IF EXISTS saas_learning.points_rule;
