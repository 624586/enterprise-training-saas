# JVM 与内存配置参考

微服务、数据库、中间件和构建工具会共同占用内存。配置前先记录目标机器的可用内存与实际服务数量，再为操作系统和文件缓存留出余量；不要把 JVM 堆上限设置为机器总内存。

## 配置原则

- 依据服务启动后的 RSS、GC、容器内存和并发负载调整 `-Xms`、`-Xmx` 与容器限制。
- 开发环境可按需启动服务，避免同时运行不参与当前工作的服务。
- systemd 服务可通过 `MemoryMax`、`CPUQuota` 设置资源边界；调低限制前先验证启动与峰值流量。
- Compose 中的 MySQL、Redis、Nacos、RabbitMQ 和可选组件也需要单独预留空间。
- 通过压力测试和运行指标逐步调整配置，给短时峰值保留安全余量。

## 检查命令

Linux 上可使用以下命令查看当前资源：

```bash
free -h
ps -eo pid,rss,comm --sort=-rss | head
systemctl show saas-gateway --property=MemoryCurrent,MemoryMax
```

Java 服务启动参数模板位于 `deploy/linux/saas-core/systemd/`。根据实际部署资源调整模板后再安装，避免直接套用其他机器的固定值。