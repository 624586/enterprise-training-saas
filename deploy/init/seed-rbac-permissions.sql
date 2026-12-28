-- RBAC 基础权限种子（执行前确认 saas_auth 已初始化）
USE saas_auth;

INSERT INTO permission (id, parent_id, name, type, path, method, sort, create_time, update_time, deleted)
VALUES
(1001, 0, '用户服务', 3, '/us/**', NULL, 1, NOW(), NOW(), 0),
(1002, 0, '租户服务', 3, '/ts/**', NULL, 2, NOW(), NOW(), 0),
(1003, 0, '课程服务', 3, '/cs/**', NULL, 3, NOW(), NOW(), 0),
(1004, 0, '学习服务', 3, '/ls/**', NULL, 4, NOW(), NOW(), 0),
(1005, 0, '考试服务', 3, '/es/**', NULL, 5, NOW(), NOW(), 0),
(1006, 0, '交易服务', 3, '/trs/**', NULL, 6, NOW(), NOW(), 0),
(1007, 0, '支付服务', 3, '/ps/**', NULL, 7, NOW(), NOW(), 0),
(1008, 0, '营销服务', 3, '/prs/**', NULL, 8, NOW(), NOW(), 0),
(1009, 0, '消息服务', 3, '/ms/**', NULL, 9, NOW(), NOW(), 0),
(1010, 0, '互动服务', 3, '/rs/**', NULL, 10, NOW(), NOW(), 0),
(1011, 0, '搜索服务', 3, '/ss/**', NULL, 11, NOW(), NOW(), 0),
(1012, 0, '媒体服务', 3, '/mds/**', NULL, 12, NOW(), NOW(), 0),
(1013, 0, '数据服务', 3, '/ds/**', NULL, 13, NOW(), NOW(), 0),
(1014, 0, '推送服务', 3, '/push/**', NULL, 14, NOW(), NOW(), 0),
(1016, 0, '角色管理', 3, '/as/roles/**', NULL, 16, NOW(), NOW(), 0),
(1017, 0, '权限管理', 3, '/as/permissions/**', NULL, 17, NOW(), NOW(), 0)
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    type = VALUES(type),
    path = VALUES(path),
    method = VALUES(method),
    sort = VALUES(sort),
    update_time = NOW(),
    deleted = 0;
