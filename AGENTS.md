# AGENTS.md — 项目开发约定

## 项目简介

本项目是面向企业的多租户员工培训 SaaS 平台。平台包含企业组织管理、课程学习、学习推送、考试测评、积分汇总、订阅计费、站内消息与平台运营等功能。

## 技术栈

- 后端：JDK 17、Spring Boot 2.7、Spring Cloud 2021、Spring Cloud Alibaba、MyBatis-Plus、MySQL 8、Redis、RabbitMQ、Nacos
- 前端：Vue 3、TypeScript、Vite、Pinia、Vue Router、Element Plus、Axios、ECharts
- 构建与运行：Maven、Node.js/npm、Docker Compose

## 代码目录

- `backend/`：Maven 多模块后端
- `frontend/`：Vue 3 前端，包含平台端、企业管理端和员工端
- `deploy/`：Compose 文件、数据库初始化与迁移、部署模板和 API 回归脚本
- `README.md`：功能、架构和本地启动指南

## 后端模块

主要服务包括 `saas-gateway`、`saas-auth`、`saas-user`、`saas-tenant`、`saas-course`、`saas-learning`、`saas-exam`、`saas-trade`、`saas-pay`、`saas-promotion`、`saas-message`、`saas-remark`、`saas-search`、`saas-media`、`saas-data`、`saas-push` 和 `saas-platform`；`saas-common`、`saas-api` 提供共享基础设施与服务间接口。

## 关键开发约定

1. Java 包名使用 `com.saas.<模块>`；数据库名使用 `saas_*`；配置前缀使用 `saas.*`。
2. 服务代码按现有模块习惯组织为 `controller`、`service`、`service/impl`、`mapper` 和 `domain`。
3. API 使用统一响应 `R<T>`；分页使用 `PageDTO<T>` 与 `PageQuery`；业务错误抛出 `BizException`。
4. 多租户请求通过 `tenant-id` 进入 `TenantContext`，持久层沿用现有租户拦截器规则。内部调用须明确处理租户上下文。
5. 用户身份由网关验证后注入请求头；服务内通过 `UserContext` 获取当前用户。不能信任客户端传入的任意用户 ID 来查询“我的企业”等个人数据。
6. 网关路由配置负责去掉服务前缀；服务控制器不要重复添加网关前缀。
7. 服务间 Feign 客户端放在 `saas-api` 的 `com.saas.api.client`，服务启动类沿用现有 `@EnableFeignClients` 配置。
8. 实体主键、逻辑删除和自动填充时间沿用已有 MyBatis-Plus 约定。
9. 新配置使用环境变量或本地忽略文件。不要在源码、文档、日志或迁移中写入真实密码、令牌、私钥、个人路径、内网地址或真实用户数据。
10. 测试账号和测试密码通过本地 `deploy/test.env` 提供；仓库中的 `test.env.example` 与 SQL 种子仅作为无凭据模板。
11. 代码注释使用中文，命名和格式保持与所在模块一致。

## 本地开发与验证

- 先按 `README.md` 配置本地环境，再启动所需中间件、后端服务和前端。
- 后端外部 API 默认经由本机网关 `http://localhost:10010`；前端 Vite 默认运行在 `http://localhost:5173`。
- 后端 Maven 根目录为 `backend/`；前端依赖和构建目录为 `frontend/`。
- API 回归脚本位于 `deploy/test-*.ps1`。需要固定种子数据时，先创建仅用于隔离测试环境的本地副本，并填写自己的测试值。
- 不要在未确认的情况下对包含真实业务数据的数据库执行测试脚本或迁移。

## 安全与隐私

- 不提交 `.env`、真实环境变量文件、数据库备份、虚拟机镜像、用户上传内容、认证令牌或可登录的默认测试账号。
- 本地 Compose 端口默认绑定回环接口。确需从其他设备访问时，在自己的本地环境文件中显式配置。
- 对已有数据库应用迁移前，核对目标库、迁移范围和备份状态；测试种子仅用于隔离测试库。