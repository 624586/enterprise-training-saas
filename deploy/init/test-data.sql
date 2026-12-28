-- 企业员工培训 SaaS 平台 - 全模块测试种子数据
-- 使用前请把下列占位值替换为隔离测试环境的账号、密码 BCrypt 哈希和随机邀请码。
-- 对应手机号与密码还需写入 deploy/test.env；不要提交填写后的版本。
-- 固定企业：TEST_TENANT_001
-- 说明：INSERT IGNORE，可重复执行；不会清理已有业务数据。
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;
SET @test_admin_phone = 'REPLACE_WITH_LOCAL_ADMIN_PHONE';
SET @test_employee_phone = 'REPLACE_WITH_LOCAL_EMPLOYEE_PHONE';
SET @test_password_hash = 'REPLACE_WITH_BCRYPT_HASH';
SET @test_invite_code = 'REPLACE_WITH_RANDOM_INVITE_CODE';

USE saas_tenant;
INSERT IGNORE INTO tenant (id, name, code, logo, domain, contact_name, contact_phone, status, expire_time, create_time, update_time, deleted)
VALUES (900000000000010000, '全链路测试企业', 'TEST_TENANT_001', NULL, 'test.saas.local', '测试管理员', @test_admin_phone, 1, '2027-12-31 23:59:59', NOW(), NOW(), 0);
INSERT IGNORE INTO tenant_config (id, tenant_id, config_key, config_value, create_time, update_time)
VALUES (900000000000010001, 900000000000010000, 'test.seed', 'true', NOW(), NOW());
INSERT IGNORE INTO plan (id, name, min_seats, max_seats, price, months, features, status, create_time, update_time, deleted)
VALUES (900000000000070001, '测试基础版', 1, 50, 980.00, 12, '课程/学习/测评/成长', 1, NOW(), NOW(), 0);
INSERT IGNORE INTO subscription (id, tenant_id, plan_id, seats, start_time, end_time, status, create_time, update_time, deleted)
VALUES (900000000000070002, 900000000000010000, 900000000000070001, 50, '2026-01-01 00:00:00', '2027-12-31 23:59:59', 1, NOW(), NOW(), 0);
INSERT IGNORE INTO bill (id, tenant_id, order_id, subscription_id, amount, discount_amount, points_deduction, pay_amount, status, pay_time, create_time, update_time, deleted)
VALUES (900000000000070003, 900000000000010000, 900000000000120001, 900000000000070002, 980.00, 100.00, 0.00, 880.00, 1, NOW(), NOW(), NOW(), 0);
INSERT IGNORE INTO invite_code (id, tenant_id, code, department_id, role_id, max_times, used_times, expire_time, status, create_by, create_time, update_time, deleted)
VALUES (900000000000070004, 900000000000010000, @test_invite_code, 900000000000040002, 900000000000030002, 100, 2, '2027-12-31 23:59:59', 1, 900000000000020001, NOW(), NOW(), 0);
INSERT IGNORE INTO seat_usage (id, tenant_id, used_seats, update_time)
VALUES (900000000000070005, 900000000000010000, 2, NOW());

USE saas_user;
INSERT IGNORE INTO `user` (id, phone, username, password, name, icon, gender, status, create_time, update_time, deleted)
VALUES (900000000000020001, @test_admin_phone, 'test_admin', @test_password_hash, '测试管理员', NULL, 0, 1, NOW(), NOW(), 0);
INSERT IGNORE INTO `user` (id, phone, username, password, name, icon, gender, status, create_time, update_time, deleted)
VALUES (900000000000020002, @test_employee_phone, 'test_employee', @test_password_hash, '测试员工', NULL, 0, 1, NOW(), NOW(), 0);
INSERT IGNORE INTO department (id, tenant_id, parent_id, name, sort, create_time, update_time, deleted)
VALUES (900000000000040001, 900000000000010000, 0, '人力资源部', 1, NOW(), NOW(), 0);
INSERT IGNORE INTO department (id, tenant_id, parent_id, name, sort, create_time, update_time, deleted)
VALUES (900000000000040002, 900000000000010000, 900000000000040001, '技术培训组', 1, NOW(), NOW(), 0);
INSERT IGNORE INTO member (id, tenant_id, user_id, department_id, role_id, employee_no, status, join_time, create_time, update_time, deleted)
VALUES (900000000000050001, 900000000000010000, 900000000000020001, 900000000000040001, 900000000000030001, 'ADMIN001', 1, NOW(), NOW(), NOW(), 0);
INSERT IGNORE INTO member (id, tenant_id, user_id, department_id, role_id, employee_no, status, join_time, create_time, update_time, deleted)
VALUES (900000000000050002, 900000000000010000, 900000000000020002, 900000000000040002, 900000000000030002, 'EMP001', 1, NOW(), NOW(), NOW(), 0);

USE saas_auth;
INSERT IGNORE INTO role (id, tenant_id, name, code, description, create_time, update_time, deleted)
VALUES (900000000000030001, 900000000000010000, '企业管理员', 'tenant_admin', '测试管理员角色', NOW(), NOW(), 0);
INSERT IGNORE INTO role (id, tenant_id, name, code, description, create_time, update_time, deleted)
VALUES (900000000000030002, 900000000000010000, '员工', 'member', '默认员工角色', NOW(), NOW(), 0);
INSERT IGNORE INTO permission (id, parent_id, name, type, path, method, sort, create_time, update_time, deleted) VALUES
(900000000000060001, 0, '用户服务', 3, '/us/**', NULL, 1, NOW(), NOW(), 0),
(900000000000060002, 0, '租户服务', 3, '/ts/**', NULL, 2, NOW(), NOW(), 0),
(900000000000060003, 0, '课程服务', 3, '/cs/**', NULL, 3, NOW(), NOW(), 0),
(900000000000060004, 0, '学习服务', 3, '/ls/**', NULL, 4, NOW(), NOW(), 0),
(900000000000060005, 0, '测评服务', 3, '/es/**', NULL, 5, NOW(), NOW(), 0),
(900000000000060006, 0, '交易服务', 3, '/trs/**', NULL, 6, NOW(), NOW(), 0),
(900000000000060007, 0, '支付服务', 3, '/ps/**', NULL, 7, NOW(), NOW(), 0),
(900000000000060008, 0, '营销服务', 3, '/prs/**', NULL, 8, NOW(), NOW(), 0),
(900000000000060009, 0, '消息服务', 3, '/ms/**', NULL, 9, NOW(), NOW(), 0),
(900000000000060010, 0, '互动服务', 3, '/rs/**', NULL, 10, NOW(), NOW(), 0),
(900000000000060011, 0, '搜索服务', 3, '/ss/**', NULL, 11, NOW(), NOW(), 0),
(900000000000060012, 0, '媒体服务', 3, '/mds/**', NULL, 12, NOW(), NOW(), 0),
(900000000000060013, 0, '数据服务', 3, '/ds/**', NULL, 13, NOW(), NOW(), 0),
(900000000000060014, 0, '推送服务', 3, '/push/**', NULL, 14, NOW(), NOW(), 0),
(900000000000060016, 0, '角色管理', 3, '/as/roles/**', NULL, 16, NOW(), NOW(), 0),
(900000000000060017, 0, '权限管理', 3, '/as/permissions/**', NULL, 17, NOW(), NOW(), 0);
INSERT IGNORE INTO role_permission (id, tenant_id, role_id, permission_id) VALUES
(900000000000061001, 900000000000010000, 900000000000030001, 900000000000060001),
(900000000000061002, 900000000000010000, 900000000000030001, 900000000000060002),
(900000000000061003, 900000000000010000, 900000000000030001, 900000000000060003),
(900000000000061004, 900000000000010000, 900000000000030001, 900000000000060004),
(900000000000061005, 900000000000010000, 900000000000030001, 900000000000060005),
(900000000000061006, 900000000000010000, 900000000000030001, 900000000000060006),
(900000000000061007, 900000000000010000, 900000000000030001, 900000000000060007),
(900000000000061008, 900000000000010000, 900000000000030001, 900000000000060008),
(900000000000061009, 900000000000010000, 900000000000030001, 900000000000060009),
(900000000000061010, 900000000000010000, 900000000000030001, 900000000000060010),
(900000000000061011, 900000000000010000, 900000000000030001, 900000000000060011),
(900000000000061012, 900000000000010000, 900000000000030001, 900000000000060012),
(900000000000061013, 900000000000010000, 900000000000030001, 900000000000060013),
(900000000000061014, 900000000000010000, 900000000000030001, 900000000000060014),
(900000000000061016, 900000000000010000, 900000000000030001, 900000000000060016),
(900000000000061017, 900000000000010000, 900000000000030001, 900000000000060017),
(900000000000061101, 900000000000010000, 900000000000030002, 900000000000060003),
(900000000000061102, 900000000000010000, 900000000000030002, 900000000000060004),
(900000000000061103, 900000000000010000, 900000000000030002, 900000000000060005),
(900000000000061104, 900000000000010000, 900000000000030002, 900000000000060009),
(900000000000061105, 900000000000010000, 900000000000030002, 900000000000060010),
(900000000000061106, 900000000000010000, 900000000000030002, 900000000000060011);

USE saas_course;
INSERT IGNORE INTO course (id, tenant_id, name, cover_url, intro, status, create_by, publish_time, create_time, update_time, deleted)
VALUES (900000000000080001, 900000000000010000, '全链路测试课程', 'https://example.com/test-cover.png', '用于课程、学习、搜索、推送和报表测试', 2, 900000000000020001, NOW(), NOW(), NOW(), 0);
INSERT IGNORE INTO chapter (id, tenant_id, course_id, name, sort, create_time, update_time, deleted)
VALUES (900000000000080002, 900000000000010000, 900000000000080001, '第一章 培训基础', 1, NOW(), NOW(), 0);
INSERT IGNORE INTO section (id, tenant_id, course_id, chapter_id, name, type, video_url, duration, sort, create_time, update_time, deleted)
VALUES (900000000000080003, 900000000000010000, 900000000000080001, 900000000000080002, '培训导学视频', 1, 'https://example.com/test.mp4', 600, 1, NOW(), NOW(), 0);
INSERT IGNORE INTO section (id, tenant_id, course_id, chapter_id, name, type, video_url, duration, sort, create_time, update_time, deleted)
VALUES (900000000000080004, 900000000000010000, 900000000000080001, 900000000000080002, '培训课后测验', 2, NULL, 0, 2, NOW(), NOW(), 0);
INSERT IGNORE INTO knowledge_point (id, tenant_id, course_id, section_id, name, content, create_time, update_time, deleted)
VALUES (900000000000080005, 900000000000010000, 900000000000080001, 900000000000080003, '培训目标', '理解培训目标与学习路径', NOW(), NOW(), 0);

USE saas_learning;
INSERT IGNORE INTO lesson (id, tenant_id, employee_id, course_id, source, push_task_id, deadline, status, latest_section_id, latest_learn_time, learned_sections, create_time, update_time, deleted)
VALUES (900000000000090001, 900000000000010000, 900000000000020002, 900000000000080001, 1, NULL, '2027-06-30 23:59:59', 2, 900000000000080003, NOW(), 1, NOW(), NOW(), 0);
INSERT IGNORE INTO learning_record (id, tenant_id, lesson_id, employee_id, section_id, moment, duration, finished, finish_time, create_time, update_time, deleted)
VALUES (900000000000090002, 900000000000010000, 900000000000090001, 900000000000020002, 900000000000080003, 600, 600, 1, NOW(), NOW(), NOW(), 0);
INSERT IGNORE INTO learning_time (id, tenant_id, employee_id, stat_date, duration, create_time, update_time)
VALUES (900000000000090003, 900000000000010000, 900000000000020002, CURRENT_DATE, 600, NOW(), NOW());
INSERT IGNORE INTO points_record (id, tenant_id, user_id, type, source_id, points, description, create_time)
VALUES (900000000000100005, 900000000000010000, 900000000000020002, 5, 900000000000090001, 1, '种子数据：完成学习任务', NOW());

USE saas_exam;
CREATE TABLE IF NOT EXISTS exam_question (
  id BIGINT NOT NULL,
  tenant_id BIGINT NOT NULL,
  exam_id BIGINT NOT NULL,
  question_id BIGINT NOT NULL,
  sort INT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_exam (exam_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='考试题目关联';
INSERT IGNORE INTO question (id, tenant_id, name, type, difficulty, score, create_by, create_time, update_time, deleted)
VALUES (900000000000110001, 900000000000010000, '企业培训的完成记录保存在哪里？', 1, 1, 5, 900000000000020001, NOW(), NOW(), 0);
INSERT IGNORE INTO question_detail (id, options, answer, analysis)
VALUES (900000000000110001, JSON_ARRAY('学习记录表', '用户头像', '企业公告', '优惠券'), '1', '完成情况记录在学习记录中');
INSERT IGNORE INTO exam (id, tenant_id, course_id, section_id, name, type, total_score, duration, create_time, update_time, deleted)
VALUES (900000000000110002, 900000000000010000, 900000000000080001, 900000000000080004, '培训课后测验', 1, 5, 600, NOW(), NOW(), 0);
INSERT IGNORE INTO exam_question (id, tenant_id, exam_id, question_id, sort)
VALUES (900000000000110003, 900000000000010000, 900000000000110002, 900000000000110001, 1);
INSERT IGNORE INTO exam_record (id, tenant_id, exam_id, employee_id, score, total_score, duration, commit_time, status, create_time, update_time, deleted)
VALUES (900000000000110004, 900000000000010000, 900000000000110002, 900000000000020002, 5, 5, 60, NOW(), 1, NOW(), NOW(), 0);
INSERT IGNORE INTO exam_record_detail (id, tenant_id, exam_record_id, question_id, answer, correct, score, create_time)
VALUES (900000000000110005, 900000000000010000, 900000000000110004, 900000000000110001, '1', 1, 5, NOW());

USE saas_trade;
INSERT IGNORE INTO `order` (id, tenant_id, user_id, plan_id, seats, months, user_coupon_id, total_amount, discount_amount, real_amount, status, pay_time, create_time, update_time, deleted)
VALUES (900000000000120001, 900000000000010000, 900000000000020001, 900000000000070001, 20, 12, 900000000000140002, 980.00, 100.00, 880.00, 4, NOW(), NOW(), NOW(), 0);
INSERT IGNORE INTO order_detail (id, tenant_id, order_id, item_type, item_id, item_name, price, create_time)
VALUES (900000000000120002, 900000000000010000, 900000000000120001, 'subscription_plan', 900000000000070001, '测试基础版', 980.00, NOW());

USE saas_pay;
INSERT IGNORE INTO pay_record (id, tenant_id, order_id, amount, channel, status, trade_no, pay_time, create_time, update_time)
VALUES (900000000000130001, 900000000000010000, 900000000000120001, 880.00, 'mock', 1, 'MOCK-SEED-0001', NOW(), NOW(), NOW());
INSERT IGNORE INTO refund (id, tenant_id, order_id, amount, reason, status, create_time, update_time)
VALUES (900000000000130002, 900000000000010000, 900000000000120001, 100.00, '种子测试退款待审核', 0, NOW(), NOW());

USE saas_promotion;
INSERT IGNORE INTO coupon (id, tenant_id, name, type, discount, threshold, total_num, issued_num, per_limit, begin_time, end_time, status, create_time, update_time, deleted)
VALUES (900000000000140001, 900000000000010000, '测试满减券', 1, 100.00, 500.00, 100, 1, 1, '2026-01-01 00:00:00', '2027-12-31 23:59:59', 1, NOW(), NOW(), 0);
INSERT IGNORE INTO user_coupon (id, tenant_id, user_id, coupon_id, status, used_time, create_time)
VALUES (900000000000140002, 900000000000010000, 900000000000020001, 900000000000140001, 1, NOW(), NOW());

USE saas_message;
INSERT IGNORE INTO message (id, tenant_id, user_id, title, content, type, read_flag, create_time)
VALUES (900000000000150001, 900000000000010000, 900000000000020002, '测试未读消息', '这是一条用于消息中心测试的未读站内信', 1, 0, NOW());
INSERT IGNORE INTO notice (id, tenant_id, title, content, target_type, create_by, create_time, update_time, deleted)
VALUES (900000000000150002, 900000000000010000, '测试公告', '这是一条企业公告测试数据', 1, 900000000000020001, NOW(), NOW(), 0);
INSERT IGNORE INTO sms_record (id, tenant_id, phone, template, params, status, create_time)
VALUES (900000000000150003, 900000000000010000, @test_employee_phone, 'TEST_TEMPLATE', '{"name":"测试员工"}', 1, NOW());

USE saas_remark;
INSERT IGNORE INTO comment (id, tenant_id, biz_type, biz_id, user_id, parent_id, content, create_time, update_time, deleted)
VALUES (900000000000160001, 900000000000010000, 'course', 900000000000080001, 900000000000020002, 0, '测试评论：课程内容清晰', NOW(), NOW(), 0);
INSERT IGNORE INTO liked_record (id, tenant_id, biz_type, biz_id, user_id, create_time)
VALUES (900000000000160002, 900000000000010000, 'course', 900000000000080001, 900000000000020002, NOW());
INSERT IGNORE INTO report (id, tenant_id, biz_type, biz_id, user_id, reason, status, create_time, update_time)
VALUES (900000000000160003, 900000000000010000, 'comment', 900000000000160001, 900000000000020001, '测试举报原因', 0, NOW(), NOW());
INSERT IGNORE INTO private_message (id, tenant_id, from_user_id, to_user_id, content, read_flag, create_time)
VALUES (900000000000160004, 900000000000010000, 900000000000020001, 900000000000020002, '测试私信：请及时完成培训', 0, NOW());

USE saas_media;
INSERT IGNORE INTO media (id, tenant_id, name, url, type, size, duration, create_by, create_time, deleted)
VALUES (900000000000170001, 900000000000010000, '测试封面.png', '/mds/files/test-cover.png', 'image/png', 10240, 0, 900000000000020001, NOW(), 0);

USE saas_push;
INSERT IGNORE INTO push_task (id, tenant_id, title, content_type, target_type, target_value, course_id, exam_id, deadline, required, total, success, fail, status, create_by, create_time, update_time, deleted)
VALUES (900000000000180001, 900000000000010000, '全链路测试课程推送', 1, 3, '900000000000020002', 900000000000080001, NULL, '2027-06-30 23:59:59', 1, 1, 1, 0, 2, 900000000000020001, NOW(), NOW(), 0);
INSERT IGNORE INTO push_task_detail (id, tenant_id, push_task_id, employee_id, status, error_msg, create_time, update_time)
VALUES (900000000000180002, 900000000000010000, 900000000000180001, 900000000000020002, 1, NULL, NOW(), NOW());

USE saas_data;
INSERT IGNORE INTO daily_stat (id, tenant_id, stat_date, active_users, learn_duration, finished_sections, exam_pass_num, create_time)
VALUES (900000000000200001, 900000000000010000, CURRENT_DATE, 1, 600, 1, 1, NOW());

SET FOREIGN_KEY_CHECKS = 1;
-- 完成
UPDATE saas_user.`user` SET platform_role = 'PLATFORM_ADMIN' WHERE id = 900000000000020001;
