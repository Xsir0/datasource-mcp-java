# Java DataSource MCP

默认使用 Docker 多阶段构建，Maven 和 JDK 都在容器里，不依赖本机 Java 版本。

容器部署：

```bash
cd java-service
docker compose build --no-cache
docker compose up -d
```

停止服务：

```bash
cd java-service
docker compose down
```

默认会把 `java-service/config.yaml` 挂载到容器内 `/app/config.yaml`。

如果只是想单独构建镜像，不启动容器：

```bash
cd java-service
docker compose build --no-cache
```
