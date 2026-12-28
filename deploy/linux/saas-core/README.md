# Linux 核心服务部署模板

本目录包含 Linux systemd 部署脚本、服务单元模板、环境变量示例和数据库迁移文件。它不包含 JAR、实际密钥或业务数据。

## 目录

- `app/`：部署时放置构建好的服务 JAR
- `config/`：各服务环境变量示例
- `scripts/`：安装、启停、状态、日志和备份脚本
- `sql/`：数据库迁移脚本
- `systemd/`：systemd 服务单元模板


## 部署前准备

- Linux 主机已安装 Java 17、Docker Engine/Compose 与 systemd。
- MySQL、Redis、Nacos、RabbitMQ 已运行，并已完成项目数据库初始化。
- 在本地按需复制 `config/*.env.example` 并填入目标主机地址与凭据；真实环境文件不得提交到仓库。
- Compose 端口默认只绑定 `127.0.0.1`。Windows/IDEA 与 VM 混合运行时，VM 的 `.env` 中 `SAAS_BIND_HOST` 应设为 VM 可从宿主机访问的 VMnet 地址，仅在该网卡上提供服务。
- 生成随机环境密钥可使用 `scripts/generate-dev-secrets.sh`。该脚本拒绝覆盖已有文件；密码轮换应按目标环境的运维流程完成。
- systemd 环境变量文件应限制为仅管理员可读，例如 `root:root` 和 `0600`。

## 安装和服务管理

当前 systemd 服务包含网关、认证、用户、租户、课程、学习、考试、消息和平台运营。部署包中准备好所需 JAR 后，在本目录执行：

网络地址统一约定：VM 上运行的 Java 服务绑定并注册为宿主机可访问的 VMnet 地址，Nacos 地址使用该 VM 地址；Windows/IDEA 服务通过宿主机 VMnet 地址绑定并注册，调用 VM 服务和中间件时使用 VM 地址。环境文件示例中的 `192.0.2.10` 是文档保留地址，使用前替换成自己的 VMnet 地址。Windows 环境由 `deploy/Load-DevEnvironment.ps1` 加载。VM 服务只绑定 VMnet 私网地址，不要改为 `0.0.0.0`；若 VMnet 地址变化，需同步更新 env 文件和 Windows 私有环境文件。

```bash
sudo bash scripts/install.sh
sudo bash scripts/start-all.sh
sudo bash scripts/status.sh
```

停止服务：

```bash
sudo bash scripts/stop-all.sh
```

查看日志：

```bash
sudo bash scripts/logs.sh
```

安装脚本使用 `/opt/saas/core` 作为默认应用目录，并通过 systemd 管理服务。按目标环境检查服务单元中的路径、端口、资源限制与环境文件位置后再安装。

## 数据库迁移与备份

迁移前核对数据库版本、SQL 作用范围和备份状态。使用有明确授权范围的数据库账号，并让客户端交互式提示密码；不要把密码放在命令参数、SQL 文件或 shell 历史中。

MySQL 逻辑备份脚本：

```bash
sudo bash scripts/backup-dev-mysql.sh --target dev
```

备份和恢复步骤见仓库中的 `deploy/数据库备份与恢复.md`。

## 可选链路追踪

Zipkin 服务单元位于 `systemd/saas-zipkin.service`。链路追踪在服务配置中默认关闭；如需启用，请在本地服务环境文件中设置 `SAAS_ZIPKIN_ENABLED` 和可达的 `SAAS_ZIPKIN_BASE_URL`。避免同时启动多个监听同一端口的 Zipkin 实例。
