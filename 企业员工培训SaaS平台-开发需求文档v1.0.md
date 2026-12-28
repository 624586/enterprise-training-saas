# 企业员工培训 SaaS 平台 — 开发需求文档 v1.0

> 多租户 · 企业推课 · 大规模推送 · 成长积分 · 订阅计费

---

## 1. 项目概述

### 1.1 定位
面向多企业的员工培训 SaaS 平台：平台服务多家企业（租户），企业按人数区间订阅付费；管理员将培训视频/课程**大规模推送**给本企业员工，员工学习、看视频、做小测、积累成长积分；企业实时掌握培训进度，员工积分可抵扣企业续费。

### 1.2 多租户层级
```
平台（SaaS 运营方）
  └── 企业（租户 Tenant，数据隔离单位，付费方）
        └── 部门（企业内组织）
              └── 员工（终端用户）
```

### 1.3 术语
| 术语 | 含义 |
|---|---|
| 平台 | 整个 SaaS 系统，平台方运营 |
| 企业/租户 | 一个客户企业，数据隔离与计费单位 |
| 部门 | 企业内组织架构节点 |
| 员工 | 企业的终端用户，接受培训 |
| 席位 | 计费单位，一个可用员工账号 |
| 推送 | 企业向大规模员工指派培训任务/通知 |
| 成长积分 | 员工学习获得的积分，可抵扣企业续费 |

---

## 2. 总体设计约束
| 项 | 决策 |
|---|---|
| 目标客户 | 多企业员工培训 SaaS（租户 = 企业） |
| 多租户隔离 | 行级 tenant_id，预留独立库混合 |
| 计费 | 区间套餐（1-50 / 51-200 / 201-500 / 501-1000 / 1000+） |
| 支付 | 模拟支付（逻辑与真实一致） |
| 文件/视频 | 本地磁盘（生产可切 MinIO/OSS） |
| 内容形态 | 企业推送的必看视频；不做分类/讲师 |
| 测评形态 | 视频后小测 |
| 成长积分 | 看视频/打卡/测验得分；可抵扣企业续费 |
| 部署 | 中间件在 Linux VM，Java 本地运行 |
| 前端 | Web（管理端 + 员工端），Vue3 + TS + Element Plus |

---

## 3. 角色与权限
| 角色 | 归属 | 关键权限 |
|---|---|---|
| 平台超管 | 平台 | 企业租户、套餐、账单、平台看板 |
| 平台运营 | 平台 | 租户跟进、账单、公告 |
| 企业管理员 | 企业 | 本企业员工/部门/课程/推送/数据/订阅 |
| 部门管理员 | 企业内部门 | 本部门成员与学习数据 |
| 员工 | 企业 | 学习、考试、成长档案 |

权限模型：**租户隔离 + 租户内 RBAC**，网关统一鉴权；跨租户访问一律拒绝。

---

## 4. 多租户设计规范
1. 租户上下文：token 含 tenantId → 网关下发 → TenantContext。
2. 自动隔离：MyBatis-Plus `TenantLineInnerInterceptor` 自动追加 `tenant_id`。
3. 需隔离表：成员、部门、课程、指派、学习、考试、积分、互动、订单、通知、推送等。
4. 公共表（不隔离）：套餐模板、系统配置。
5. 大客户：dynamic-datasource 按租户切库（预留）。
6. 越权防护 + 审计（tenant_id + userId + 操作）。
7. 员工入企：输入企业邀请码 → 绑定 tenantId（见 B11）。

---

## 5. 功能需求（按模块）
> 来源：复用=现有可用 / 改造=现有改造 / 新增=当前没有；优先级 P0/P1/P2。

### A 平台运营
| 编号 | 功能 | 需求 | 来源 | 优先级 |
|---|---|---|---|---|
| A1 | 租户管理 | 开通/停用/续费/检索 | 新增 | P0 |
| A2 | 套餐管理 | 人数区间+价格+功能项+有效期 | 新增 | P0 |
| A3 | 平台账号权限 | 超管/运营 | 改造 | P0 |
| A4 | 平台数据看板 | 企业数/活跃/收入 | 新增 | P1 |
| A5 | 租户品牌配置 | LOGO/主题色/子域 | 新增 | P1 |
| A6 | 平台公告 | 全/指定企业 | 复用 | P1 |
| A7 | 平台字典/分类模板 | 已取消 | — | — |
| A10 | 到期提醒/限制 | 到期降级 | 新增 | P1 |

### B 租户与组织
| 编号 | 功能 | 需求 | 来源 | 优先级 |
|---|---|---|---|---|
| B1 | 租户信息/品牌 | 企业资料 | 新增 | P0 |
| B3 | 成员管理 | 邀请/导入/禁用/重置 | 改造 | P0 |
| B5 | 席位管理 | 人数/区间/超限 | 新增 | P0 |
| B8 | 租户公告 | 面向本企业 | 复用 | P1 |
| B11 | 企业邀请码 | 生成邀请码；员工输入加入企业 | 新增 | P0 |

### C 内容与课程
| 编号 | 功能 | 需求 | 来源 | 优先级 |
|---|---|---|---|---|
| C1 | 课程管理 | CRUD/上下架 | 复用 | P0 |
| C2 | 章节/小节 | 以视频为主 | 复用 | P0 |
| C4 | 课件/附件 | 上传/引用/下载 | 复用 | P0 |
| C6 | 审核/发布流程 | 草稿→发布 | 新增 | P1 |
| C10 | 素材库 | 图片/视频/文档 | 复用 | P1 |
| C14 | 知识点标注 | 小节关联知识点 | 新增 | P2 |

### D 学习中心
| 编号 | 功能 | 需求 | 来源 | 优先级 |
|---|---|---|---|---|
| D1 | 我的课表 | 企业指派的视频任务 | 复用 | P0 |
| D2 | 学习进度 | 进度/完课率 | 复用 | P0 |
| D5 | 问答/讨论 | 提问/回答 | 复用 | P1 |
| D7 | 学习提醒 | 管理员提醒员工 | 改造 | P1 |
| D8 | 学习时长统计 | 日/周/月 | 复用 | P1 |

### E 测评中心
| 编号 | 功能 | 需求 | 来源 | 优先级 |
|---|---|---|---|---|
| E1 | 题库 | 多题型 | 复用 | P0 |
| E2 | 考试/练习 | 视频后小测 | 复用 | P0 |
| E3 | 自动批阅 | 客观题判分 | 复用 | P0 |
| E6 | 成绩单/证书 | 证书 | 新增 | P1 |
| E9 | 补考/重考 | 重考策略 | 新增 | P2 |

### F 成长体系
| 编号 | 功能 | 需求 | 来源 | 优先级 |
|---|---|---|---|---|
| F1 | 积分规则引擎 | 规则可配 | 改造 | P1 |
| F4 | 排行榜 | 日/周/月/赛季 | 复用 | P1 |
| F7 | 学习任务/打卡 | 任务/连续打卡 | 改造 | P1 |
| F9 | 排行奖励 | 赛季奖励 | 新增 | P2 |
| F11 | 积分抵扣续费 | 员工积分抵扣企业续费 | 新增 | P1 |

### G 互动与社区
| 编号 | 功能 | 需求 | 来源 | 优先级 |
|---|---|---|---|---|
| G2 | 评论 | 多级评论 | 复用 | P1 |
| G7 | 举报/审核 | 内容审核 | 新增 | P1 |
| G8 | 私信 | 员工私信 | 新增 | P2 |

### H 运营与营销
| 编号 | 功能 | 需求 | 来源 | 优先级 |
|---|---|---|---|---|
| H1 | 优惠券 | 满减/折扣 | 复用 | P1 |
| H2 | 兑换码 | 批量/兑换 | 复用 | P1 |
| H3 | 活动/促销 | 限时活动 | 新增 | P2 |

### I 计费与订阅
| 编号 | 功能 | 需求 | 来源 | 优先级 |
|---|---|---|---|---|
| I1 | 套餐管理 | 人数区间套餐 | 新增 | P1 |
| I2 | 订阅/续费/到期 | 下单/生效 | 新增 | P1 |
| I4 | 账单/发票 | 账单发票 | 新增 | P1 |
| I6 | 支付 | 模拟支付（逻辑完整） | 复用 | P1 |
| I7 | 退款 | 订单退款 | 复用 | P1 |
| I8 | 升级/降级 | 补差价 | 新增 | P1 |
| I9 | 优惠券/积分抵扣 | 订阅用券 + 积分抵扣 | 复用/新增 | P1 |

### J 消息通知
| 编号 | 功能 | 需求 | 来源 | 优先级 |
|---|---|---|---|---|
| J1 | 站内信 | 消息中心 | 复用 | P0 |
| J4 | 学习/考试提醒 | 定时触达 | 改造 | P1 |
| J6 | 消息中心 | 分类/未读 | 改造 | P1 |

### K 数据与报表
| 编号 | 功能 | 需求 | 来源 | 优先级 |
|---|---|---|---|---|
| K1 | 企业学习看板 | 管理员看员工进度 | 复用 | P1 |
| K2 | 完课率/活跃度 | 按课程/部门 | 复用 | P1 |
| K3 | 考试成绩分析 | 分布/正确率 | 复用 | P1 |

### L 搜索与推荐
| 编号 | 功能 | 需求 | 来源 | 优先级 |
|---|---|---|---|---|
| L4 | 知识库搜索 | 推送视频/知识检索（ES） | 新增 | P1 |

### N 视频
| 编号 | 功能 | 需求 | 来源 | 优先级 |
|---|---|---|---|---|
| N1 | 点播视频 | 上传/播放（本地磁盘） | 复用 | P0 |
| N2 | 转码/加密 | ffmpeg 自建 | 新增 | P2 |

### O 系统与运维
| 编号 | 功能 | 需求 | 来源 | 优先级 |
|---|---|---|---|---|
| O1 | 登录方式 | 账号/短信/扫码/OAuth | 复用 | P0 |
| O2 | 统一鉴权/网关 | 网关鉴权+租户上下文 | 复用 | P0 |
| O3 | 操作审计 | 审计日志（简略） | 新增 | P1 |
| O5 | 定时任务 | XXL-Job | 复用 | P1 |
| O6 | 消息队列/异步 | RabbitMQ | 复用 | P0 |
| O7 | 文件存储 | 本地磁盘 | 复用 | P0 |
| O15 | 容器化/CI-CD | Docker/K8s | 新增 | P2 |

### Q 推送中心（大规模推送）
| 编号 | 功能 | 需求 | 来源 | 优先级 |
|---|---|---|---|---|
| Q1 | 创建推送任务 | 对象/内容/期限/必学/附考试 | 新增 | P0 |
| Q2 | 异步执行 | 提交返回 taskId，后台执行 | 新增 | P0 |
| Q3 | 进度与统计 | 总数/成功/失败/完课率 | 新增 | P1 |
| Q4 | 失败重推/断点续推 | 重试 | 新增 | P1 |
| Q5 | 撤回/暂停 | 撤回任务 | 新增 | P2 |
| Q6 | 通知下发 | 站内信/短信批量（限流） | 新增 | P1 |

---

## 6. 大规模推送技术设计

### 6.1 处理链路
```
管理员提交推送
  → 创建 push_task（待执行），立即返回 taskId
  → 解析员工列表（分页/分片）
  → 分批投递到 RabbitMQ
  → 多消费者并行：批量写“指派学习” + 生成通知
  → Redis 原子计数累加成功/失败
  → 更新 push_task 进度
  → 失败明细入重试队列，支持断点续推
```

### 6.2 关键设计点
| 设计点 | 方案 |
|---|---|
| 异步化 | 提交即返回，后台异步执行 |
| 削峰 | MQ 拆分消息，消费者平滑消费 |
| 分批+分片 | 每批 500~1000，多消费者并行 |
| 批量写库 | JDBC batch / MyBatis 批量插入 |
| 幂等 | 唯一索引 (push_task_id, employee_id) |
| 限流 | 令牌桶/Sentinel 限流 DB、短信、推送 |
| 进度统计 | Redis INCR 累加，任务表实时可查 |
| 失败重试 | 失败明细入重试队列，断点续推 |
| 大表优化 | 指派记录表按 tenant_id 分表 + 归档 |

### 6.3 数据模型
| 表 | 关键字段 |
|---|---|
| push_task | id, tenant_id, title, content_type, target_type, target_value, total, success, fail, status, deadline |
| push_task_detail | id, push_task_id, employee_id, status, error_msg；唯一键 (push_task_id, employee_id) |
| lesson(指派) | id, tenant_id, employee_id, course_id, source, deadline, status |

---

## 7. 计费与订阅
- 套餐 = 人数区间 + 价格 + 功能项 + 有效期。
- 人数口径 = 启用员工数（席位）；超区间拦截/提示升级。
- 升级立即补差价；降级到期生效；到期：宽限→限制→停用。
- 模拟支付：下单→支付→回调→订阅生效→账单。
- 积分抵扣：员工积分按规则折算续费抵扣额。

| 套餐 | 人数区间 | 计费 | 功能项 |
|---|---|---|---|
| 基础版 | 1–50 | ¥X/年 | 课程/学习/小测 |
| 专业版 | 51–200 | ¥Y/年 | 成长/数据/搜索 |
| 企业版 | 201–500 | ¥Z/年 | 开放平台 |
| 旗舰版 | 501+ | 面议 | 全部 |

---

## 8. 数据库设计

### 9.1 规范
- 业务表统一带：`tenant_id, create_time, update_time, deleted`。
- 主键雪花 ID；逻辑删除；租户表索引以 `(tenant_id, ...)` 开头。

### 9.2 核心表清单
| 域 | 核心表 |
|---|---|
| 租户域 | tenant, tenant_config, tenant_plan, subscription, bill, seat_usage, invite_code |
| 组织域 | department, member, role, role_permission, audit_log |
| 内容域 | course, chapter, section, material, knowledge_point |
| 学习域 | lesson(指派), learning_record, learning_time, qna |
| 测评域 | question, question_detail, exam, exam_record, exam_record_detail, certificate |
| 成长域 | points_rule, points_record, points_board, points_board_season, task, task_record, medal, user_medal, growth_profile |
| 互动域 | comment, report, private_message |
| 营销域 | coupon, user_coupon, exchange_code, activity |
| 计费域 | order, order_detail, pay_record, refund |
| 消息域 | message, notice |
| 推送域 | push_task, push_task_detail |

---

## 9. 接口清单（示例）
| 模块 | 主要接口 |
|---|---|
| 平台/租户 | POST /tenants; GET /tenants/page; POST /plans; GET /platform/dashboard |
| 组织/邀请码 | POST /departments; POST /members/import; POST /invite-codes; POST /members/join-by-invite |
| 内容 | POST /courses; POST /courses/{id}/sections; POST /materials; POST /courses/{id}/publish |
| 学习 | GET /lessons/my; GET /learning-records/course/{id}; POST /learning-records; GET /learning-time/stat |
| 测评 | POST /exams; POST /exams/details; GET /exams/page; POST /exams/{id}/retake |
| 成长 | GET /points/board; GET /points/rules; POST /tasks/checkin; GET /growth/profile |
| 推送 | POST /push/tasks; GET /push/tasks/{id}/progress; POST /push/tasks/{id}/retry |
| 计费 | POST /orders; POST /pay/mock/callback; GET /bills; POST /subscriptions/upgrade |
| 消息 | GET /messages; PUT /messages/{id}/read; POST /notices/remind |
| 数据 | GET /dashboard/tenant; GET /reports/completion; GET /reports/exam |
| 搜索 | GET /search/knowledge?keyword= |

---

## 10. 非功能需求
- 隔离与安全：租户强隔离、越权防护、审计、敏感数据保护。
- 性能：P95 目标；排行榜/推送/热点用 Redis + MQ 削峰。
- 可用性：Sentinel 熔断降级；关键链路幂等。
- 一致性：下单/支付/订阅用 Seata 或本地消息表。
- 可扩展：水平扩展、分表、动态数据源。
- 可观测：日志、监控、链路追踪。

---

## 11. 部署架构（Linux 中间件）
| 中间件 | 端口 | 用途 |
|---|---|---|
| MySQL | 3306 | 各服务数据库 |
| Redis | 6379 | 缓存/锁/排行/推送计数 |
| Nacos | 8848/9848 | 注册+配置中心 |
| RabbitMQ | 5672/15672 | 消息队列（削峰） |
| Elasticsearch | 9200 | 知识库搜索 |
| Seata | 8099 | 分布式事务 |
| XXL-Job Admin | 8080 | 定时任务 |
| Sentinel Dashboard | 8858 | 限流熔断 |

```bash
# 安装 Docker
curl -fsSL https://get.docker.com | bash && systemctl enable --now docker

docker run -d --name mysql -p 3306:3306 -e MYSQL_ROOT_PASSWORD="${MYSQL_ROOT_PASSWORD:?请先设置强密码}" -v /data/mysql:/var/lib/mysql mysql:8.0
docker run -d --name redis -p 6379:6379 -v /data/redis:/data redis:6.2 redis-server --appendonly yes
docker run -d --name nacos -p 8848:8848 -p 9848:9848 -e MODE=standalone nacos/nacos-server:v2.2.0
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3.11-management
docker run -d --name es -p 9200:9200 -e discovery.type=single-node -e "ES_JAVA_OPTS=-Xms512m -Xmx512m" elasticsearch:7.17.0
# Seata / XXL-Job / Sentinel 按官方镜像启动
```

- Nacos：新建命名空间 → 导入 shared-* 与各服务配置 → 地址改 VM IP。
- 启动顺序：MySQL → Redis → Nacos → RabbitMQ → ES → Seata → XXL-Job → Sentinel → Java 微服务（本地）。
- Java 本地连接：bootstrap 的 nacos.server-addr 改 VM_IP:8848 + 命名空间。

---

## 12. 分期计划
| 阶段 | 范围 | 目标 |
|---|---|---|
| 一期（核心闭环） | A1,A2,A3,B1,B3,B5,B11,C1,C2,C4,C6,C10,D1,D2,D8,E1,E2,E3,N1,O1,O2,O7,J1,Q1,Q2 | 开租户、邀请码入企、推课、学习、小测 |
| 二期（成长与运营） | F1,F4,F7,F9,F11,G2,G7,G8,J4,J6,K1,K2,K3,L4,E6,E9,C14,D7,N2,O5,Q3,Q4,Q6 | 成长体系+数据+运营+大规模推送 |
| 三期（商业化运营） | I1,I2,I4,I6,I7,I8,I9,A4,A5,A6,A9,A10,H1,H2,H3,O3,O15 | 商业化闭环 |

---

## 13. 验收标准（关键场景）
1. 企业 A、B 数据完全隔离。
2. 管理员生成邀请码，员工输入邀请码成功加入企业。
3. 管理员向 10 万员工推送必学视频，异步执行、进度可查、失败可重推。
4. 员工完成视频后触发小测，自动批阅并记入成长积分。
5. 员工积分累积，企业续费账单显示积分抵扣额。
6. 管理员看板可查看完课率、成绩分布。
7. 模拟支付全链路可用。

---

## 14. 技术栈
| 层 | 技术 |
|---|---|
| 后端 | Java 17, Spring Boot/Cloud, Nacos, Gateway, OpenFeign, Sentinel, Seata, MyBatis-Plus |
| 存储 | MySQL, Redis, Elasticsearch |
| 消息/任务 | RabbitMQ, XXL-Job |
| 多租户 | TenantLineInnerInterceptor, dynamic-datasource |
| 前端 | Vue3 + TypeScript + Vite + Pinia + Element Plus |
| 部署 | Linux VM + Docker；Java 本地运行 |
