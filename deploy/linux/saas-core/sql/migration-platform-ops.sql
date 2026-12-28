-- 平台运营域升级：平台角色与 API Key 清理；全局字典功能已移除
SET NAMES utf8mb4;

SET @column_exists := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = 'saas_user' AND TABLE_NAME = 'user' AND COLUMN_NAME = 'platform_role'
);
SET @ddl := IF(@column_exists = 0,
    'ALTER TABLE saas_user.`user` ADD COLUMN platform_role VARCHAR(32) NOT NULL DEFAULT ''NONE'' COMMENT ''NONE/PLATFORM_OPS/PLATFORM_ADMIN'' AFTER status',
    'SELECT 1');
PREPARE platform_role_stmt FROM @ddl;
EXECUTE platform_role_stmt;
DEALLOCATE PREPARE platform_role_stmt;

-- 不在迁移中按固定手机号提升账号权限。请在核验目标账号后单独分配平台角色。

CREATE DATABASE IF NOT EXISTS saas_platform DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE saas_platform;

DROP TABLE IF EXISTS platform_api_key;

DROP TABLE IF EXISTS platform_dictionary;
