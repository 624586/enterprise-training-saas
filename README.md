# 企业员工培训 SaaS 平台

面向企业的多租户员工培训平台开发项目，提供组织与权限管理、课程学习、学习推送、考试测评、企业学习数据及订阅管理等功能。

项目采用 Spring Cloud 微服务后端和 Vue 3 前端，适合本地开发、流程演示和二次开发。当前仍有模拟或本地实现的模块，详见[当前边界](#当前边界)。

## 功能概览

- **多租户与组织管理**：企业、部门、员工、邀请码、成员角色与权限管理。
- **课程与学习**：课程、章节、小节、学习指派、进度记录和企业学习看板。
- **学习推送**：支持按企业成员、部门或指定名单创建推送任务，并查看执行进度。
- **考试与证书**：题库、组卷、答题、自动批阅、成绩记录和通过考试后的证书。
- **企业积分**：员工完成学习任务后累计企业积分，企业端汇总展示。
- **搜索与视频**：搜索 API 可选接入 Elasticsearch；视频可选通过 FFmpeg 转为 AES-128 加密 HLS，并由员工端播放器播放。
- **订阅与计费**：席位订阅、订单、模拟支付、退款和账单；支持优惠券、兑换码及发票申请处理。
- **平台运营**：企业入驻审核、平台账号、兑换码、运营数据与关键操作审计。
- **消息与互动**：站内消息、公告、提醒、评论、点赞、举报和私信。

## 技术架构

```mermaid
flowchart LR
  Web[Vue 3 前端] --> Gateway[Spring Cloud Gateway]
  Gateway --> Services[认证、组织、课程、学习、考试、计费等服务]
  Services --> MySQL[(MySQL 8)]
  Services --> Redis[(Redis)]
  Services --> Nacos[Nacos 服务发现]
  Push[推送服务] --> RabbitMQ[RabbitMQ]
```

### 技术栈

| 部分 | 技术 |
| --- | --- |
| 后端 | Java 17、Spring Boot 2.7、Spring Cloud、Spring Cloud Alibaba、MyBatis-Plus、OpenFeign |
| 前端 | Vue 3、TypeScript、Vite、Pinia、Vue Router、Element Plus、ECharts |
| 基础设施 | MySQL 8、Redis、RabbitMQ、Nacos、Docker Compose |

## 后端服务

所有外部 API 默认经过网关 `http://localhost:10010`。网关会去掉服务前缀后转发到对应微服务。

| 服务 | 模块 | 本地端口 | 网关前缀 |
| --- | --- | ---: | --- |
| API 网关 | `saas-gateway` | 10010 | — |
| 认证与权限 | `saas-auth` | 8081 | `/as` |
| 用户与成员 | `saas-user` | 8082 | `/us` |
| 企业与订阅 | `saas-tenant` | 8083 | `/ts` |
| 课程 | `saas-course` | 8084 | `/cs` |
| 学习 | `saas-learning` | 8085 | `/ls` |
| 考试 | `saas-exam` | 8086 | `/es` |
| 交易订单 | `saas-trade` | 8087 | `/trs` |
| 支付 | `saas-pay` | 8088 | `/ps` |
| 优惠券与兑换码 | `saas-promotion` | 8089 | `/prs` |
| 消息 | `saas-message` | 8090 | `/ms` |
| 评论与互动 | `saas-remark` | 8091 | `/rs` |
| 搜索 | `saas-search` | 8092 | `/ss` |
| 媒体 | `saas-media` | 8093 | `/mds` |
| 数据报表 | `saas-data` | 8094 | `/ds` |
| 学习推送 | `saas-push` | 8095 | `/push` |
| 平台运营 | `saas-platform` | 8097 | `/ops` |

`saas-common` 和 `saas-api` 提供微服务共用组件、DTO 与 Feign 客户端。

## 本地开发

### 环境要求

- JDK 17
- Maven 3.8 或更新版本
- Node.js 22 和 npm
- Docker Compose v2
- FFmpeg（可选；仅启用视频转码时需要）
- 建议使用独立的本地开发数据库和测试账号

### 1. 配置并启动中间件

从项目根目录复制 Compose 环境变量模板：

```powershell
Copy-Item .\deploy\docker-compose.env.example .\deploy\.env
```

编辑 `deploy/.env`：本机开发默认绑定 `127.0.0.1`，并为 MySQL、Redis、RabbitMQ、Nacos 和 JWT 配置独立的随机开发密钥。需要从其他设备访问时，才设置 `SAAS_BIND_HOST`。不要把填写后的 `.env` 提交到 Git。

启动基础依赖：

```powershell
docker compose --env-file .\deploy\.env -f .\deploy\docker-compose.yml up -d mysql redis nacos rabbitmq
```

Elasticsearch 是可选依赖，需要时单独启动：

```powershell
docker compose --env-file .\deploy\.env -f .\deploy\docker-compose.yml up -d elasticsearch
```

首次启动时，使用 MySQL 客户端在**空的本地开发数据库**中执行：

1. `deploy/init/schema.sql`
2. `deploy/init/seed-rbac-permissions.sql`

运行 API 回归时，可复制 `deploy/init/test-data.sql` 为本地忽略文件 `deploy/init/test-data.local.sql`，替换其中的测试手机号、密码 BCrypt 哈希和随机邀请码占位值，再导入隔离数据库。仓库不提供可登录的默认测试账号。

### 2. 配置并构建后端

各后端服务是独立的 Spring Boot 应用。根据 `backend/saas-*/src/main/resources/application.yml` 配置数据库、Redis、RabbitMQ 和 Nacos 连接信息，并通过进程环境变量提供凭据。

在项目根目录构建全部后端模块：

```powershell
mvn --batch-mode -f .\backend\pom.xml -DskipTests package
```

构建完成后，可在 IDE 中分别启动所需服务的 `*Application`。先启动中间件和业务依赖，再启动 API 网关。仓库当前没有一键启动全部 Java 服务的命令。

### 3. 配置并启动前端

在 `frontend/.env.local` 中填写本机网关和媒体服务地址：

```dotenv
VITE_PROXY_TARGET=http://localhost:10010
VITE_MEDIA_FILE_PROXY_TARGET=http://localhost:8093
```

安装依赖并启动开发服务器：

```powershell
cd frontend
npm ci
npm run dev
```

前端默认地址为 `http://localhost:5173`。Vite 会将 `/api` 请求代理到网关；本地静态媒体路径也可由网关转发到媒体服务。`frontend/.env.local` 是本机配置，不要提交。

### 4. 构建前端

```powershell
cd frontend
npm ci
npm run build
```

生产构建输出到 `frontend/dist/`。

## API 回归脚本

`deploy/` 目录提供注册、课程、学习、推送、考试、积分、消息、平台运营和全模块 API 回归脚本。脚本需要已启动的后端服务及隔离的测试数据环境。

运行全链路回归：

```powershell
pwsh -File .\deploy\test-full.ps1 -BaseUrl http://localhost:10010
```

测试脚本从 `deploy/test.env` 读取账号配置。可复制 `deploy/test.env.example` 后填写专用测试账号；`test.env` 和本地 SQL 副本已加入忽略规则。脚本会创建和修改测试数据，请勿对生产环境或包含真实用户数据的数据库运行。

## 数据库与部署文件

- 初始化 Schema、RBAC 种子数据和迁移脚本：`deploy/init/`
- Docker Compose 中间件定义：`deploy/docker-compose.yml`
- Linux 服务部署脚本与 systemd 模板：`deploy/linux/saas-core/`
- API 回归脚本：`deploy/test-*.ps1`
- 运维域配置、审计、限流熔断、Outbox、XXL-Job 和 Zipkin 指引：[运维域开发说明](deploy/运维域开发说明.md)
- Elasticsearch 与 FFmpeg 可选功能开关及配置：[搜索与视频处理开发配置](deploy/搜索与视频处理开发配置.md)

迁移脚本应根据目标数据库当前版本逐项选择并执行；不要在生产数据上直接运行测试数据或未经核对的迁移。

## 当前边界

- 支付使用模拟流程，未接入微信支付、支付宝等真实渠道。
- 媒体文件仍使用本地存储，未接入对象存储或 CDN；FFmpeg 转码和 AES-128 HLS 为可选开发能力，默认关闭。
- Elasticsearch 搜索为可选开发能力，默认关闭；未启用或发生故障时使用本地检索。
- 企业发票流程为人工登记或驳回，未连接税务开票平台。
- 项目面向开发与演示场景；正式部署前需自行完成安全、数据保护、容量和恢复方案评估。

## 安全提示

- 不要提交 `.env`、真实密钥、私钥、数据库备份、用户上传内容或生产数据。
- 使用本地隔离数据库进行开发和 API 回归，不要复用线上账号或凭据。
- 环境变量示例只供参考；部署时请为目标环境生成新的凭据。

## 许可证

当前仓库尚未声明开源许可证。公开源码不自动授予他人复制、修改或分发的权利；如需开放复用，请在仓库中添加所选许可证。
