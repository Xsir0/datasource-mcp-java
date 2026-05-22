# Database MCP (Java)

一个基于 Spring Boot 3 和 MCP Java SDK 的多数据源数据库 MCP 服务，提供：

- `Streamable HTTP` MCP 入口：`/mcp`
- 便于调试和集成的 REST 接口：`/tools/*`
- SQL Server / MySQL 元数据查询、分页查表、只读 SQL 执行
- 启动预热、连接池复用、定时健康检查、请求与 SQL 日志

适合把现有数据库以 MCP 工具形式暴露给大模型、Agent、内部平台或自动化脚本使用。

## 功能特性

- 多数据源管理：一个服务同时挂多个 SQL Server / MySQL 数据源
- 元数据能力完整：数据源、数据库、表、字段、索引、外键、表统计
- 安全查询：只允许只读 SQL，拦截常见危险关键字
- 分页查表：支持列选择、`WHERE` 条件、排序、分页
- MCP + REST 双入口：MCP 客户端调用和传统 HTTP 调试都方便
- 健康检查：启动时预热所有数据源，并定时执行 `SELECT 1`
- Docker 优先：默认提供 Dockerfile 和 `docker-compose.yml`

## 支持范围

### 数据库

- SQL Server
- MySQL

### MCP Tools

服务启动后会在 `/mcp` 暴露以下工具：

| Tool 名称 | 说明 |
| --- | --- |
| `get_datasources` | 获取已配置数据源列表 |
| `get_databases` | 获取指定数据源下的数据库列表 |
| `get_tables` | 获取表和视图列表 |
| `get_table_columns` | 获取字段结构 |
| `get_table_indexes` | 获取索引信息 |
| `get_table_foreign_keys` | 获取外键关系 |
| `get_table_stats` | 获取表统计信息 |
| `query_table_paginated` | 分页查询表数据 |
| `execute_sql` | 执行只读 SQL |

### REST 接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/health` | 健康检查，同时返回 MCP 入口 |
| `GET` | `/tools/datasources` | 数据源列表和健康状态 |
| `GET` | `/tools/databases` | 数据库列表 |
| `GET` | `/tools/tables` | 表 / 视图列表 |
| `GET` | `/tools/columns` | 字段信息 |
| `GET` | `/tools/indexes` | 索引信息 |
| `GET` | `/tools/foreign-keys` | 外键信息 |
| `GET` | `/tools/stats` | 表统计信息 |
| `POST` | `/tools/query` | 分页查询表数据 |
| `POST` | `/tools/execute` | 执行只读 SQL |

## 快速开始

### 1. 准备配置

复制示例配置：

```bash
cp config.example.yaml config.yaml
```

Windows PowerShell：

```powershell
Copy-Item config.example.yaml config.yaml
```

然后按实际环境修改 `config.yaml`。

### 2. 使用 Docker Compose 启动

```bash
docker compose up -d --build
```

查看服务状态：

```bash
curl http://localhost:8000/health
```

停止服务：

```bash
docker compose down
```

查看日志：

```bash
docker compose logs -f database-mcp-java
```

### 3. 本地运行

要求：

- Java 21
- Maven 3.9+

构建：

```bash
mvn -DskipTests package
```

运行：

```bash
java -jar target/database-mcp-4.0.0.jar
```

如果 `config.yaml` 不在仓库根目录，可以指定配置文件路径：

```bash
java -Dapp.config.path=/path/to/config.yaml -jar target/database-mcp-4.0.0.jar
```

也可以通过环境变量指定：

- `APP_CONFIG_PATH`
- `CONFIG_PATH`

## 配置说明

示例见 [config.example.yaml](./config.example.yaml)。

```yaml
datasources:
  factory_a8:
    type: "sqlserver"
    host: "192.168.1.4"
    port: 1433
    username: "username"
    password: "password"
    dbName: "db_name"
    desc: "SQL Server 环境"
    encrypt: false
    trust_cert: true

  dmp:
    type: "mysql"
    host: "192.168.1.4"
    port: 3306
    username: "username"
    password: "password"
    dbName: "db_name"
    desc: "MySQL 环境"
    charset: "utf8mb4"

logging:
  level: "INFO"
  file: "logs/mcp.log"
  max_size: "10MB"
  backup_count: 5

server:
  port: 8000
  host: "0.0.0.0"

health_check:
  enabled: true
  interval_minutes: 10
  timeout_seconds: 5
```

### `datasources` 字段

每个 key 代表一个数据源名称，例如 `factory_a8`、`dmp`。

通用字段：

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `type` | 是 | `sqlserver` 或 `mysql` |
| `host` | 是 | 数据库主机 |
| `port` | 否 | SQL Server 默认 `1433`，MySQL 默认 `3306` |
| `username` | 是 | 数据库用户名 |
| `password` | 是 | 数据库密码 |
| `dbName` | 建议填写 | 默认数据库名；SQL Server 下必填，MySQL 下建议填写 |
| `desc` | 否 | 数据源描述 |

SQL Server 额外字段：

| 字段 | 说明 |
| --- | --- |
| `encrypt` | JDBC `encrypt` 参数 |
| `trust_cert` | JDBC `trustServerCertificate` 参数 |
| `driver` | 仅作为配置保留，当前驱动类固定使用官方 SQL Server JDBC Driver |

MySQL 额外字段：

| 字段 | 说明 |
| --- | --- |
| `charset` | 非 `utf8mb4` 时会写入 JDBC URL 的 `characterEncoding` |

额外透传：

- 未被识别的字段会作为 JDBC 连接属性透传给驱动

### 其他配置

| 节点 | 说明 |
| --- | --- |
| `logging` | 日志级别和日志文件路径；当前实际生效的是 `level` 和 `file` |
| `server` | 服务监听地址和端口 |
| `health_check` | 定时健康检查开关、间隔和超时 |

补充说明：

- `logging.max_size` 和 `logging.backup_count` 当前版本会读取配置，但还没有接入日志滚动策略

环境变量：

| 变量 | 说明 |
| --- | --- |
| `PORT` | 覆盖服务端口 |
| `APP_CONFIG_PATH` / `CONFIG_PATH` | 指定配置文件路径 |
| `ALLOW_LEGACY_TLS10` | 允许容器内 Java 客户端启用 TLS 1.0/1.1，兼容老旧 SQL Server |

## 使用示例

### 健康检查

```bash
curl http://localhost:8000/health
```

返回示例：

```json
{
  "success": true,
  "status": "ok",
  "service": "database-mcp",
  "mcp": {
    "streamable_http": "/mcp"
  }
}
```

### 查询数据源

```bash
curl "http://localhost:8000/tools/datasources"
```

### 获取表列表

```bash
curl "http://localhost:8000/tools/tables?datasource_name=dmp&database_name=db_name"
```

### 分页查询表数据

```bash
curl -X POST "http://localhost:8000/tools/query" \
  -H "Content-Type: application/json" \
  -d '{
    "datasource_name": "dmp",
    "database_name": "db_name",
    "table_name": "orders",
    "columns": "id, order_no, status, created_at",
    "where": [
      { "column": "status", "operator": "=", "value": "PAID" },
      { "column": "created_at", "operator": ">=", "value": "2026-01-01" }
    ],
    "order_by": "created_at DESC",
    "page": 1,
    "page_size": 20
  }'
```

支持的 `where.operator`：

- `=`
- `!=`
- `>`
- `<`
- `>=`
- `<=`
- `LIKE`
- `IN`
- `IS NULL`
- `IS NOT NULL`
- `BETWEEN`

### 执行只读 SQL

```bash
curl -X POST "http://localhost:8000/tools/execute" \
  -H "Content-Type: application/json" \
  -d '{
    "datasource_name": "factory_a8",
    "database_name": "db_name",
    "sql": "SELECT TOP 10 id, name FROM dbo.users WHERE status = ?",
    "params": ["ACTIVE"]
  }'
```

说明：

- 仅允许 `SELECT` / `WITH` 开头的只读 SQL
- 禁止 `DROP`、`DELETE`、`UPDATE`、`INSERT`、`ALTER`、`EXEC`、`USE`、`SET` 等危险关键字
- 禁止 `SELECT ... INTO ...`
- MySQL 模式下会对部分 SQL Server 风格写法做兼容转换，例如 `TOP n`、`ISNULL()`、`GETDATE()`

## MCP 客户端接入

只要客户端支持 `Streamable HTTP`，将 MCP 地址指向：

```text
http://<your-host>:8000/mcp
```

服务会自动暴露上文列出的工具，无需单独编写适配层。

## 安全提示

这个项目当前没有内建鉴权、租户隔离、配额控制和审计门户：

- 不要直接暴露到公网
- 建议只部署在内网、VPN、零信任网关或反向代理之后
- 数据库账号请使用最小权限，最好是只读账号
- 即使服务层做了只读 SQL 限制，也不要把它当作唯一安全边界
- 日志中会记录请求参数和 SQL，虽然做了部分脱敏和截断，仍应避免把高敏感数据直接暴露给调用方

## 运行机制

- 配置文件默认读取仓库根目录下的 `config.yaml`
- 服务启动时会预热所有数据源连接
- `/tools/datasources` 会附带每个数据源最近一次健康检查结果
- 连接池由 HikariCP 管理，按 `数据源名 + 数据库名` 维度复用
- 默认日志文件为 `logs/mcp.log`

## Docker 相关说明

- `docker-compose.yml` 默认挂载 `./config.yaml` 到容器内 `/app/config.yaml`
- 默认挂载 `./logs` 到容器内 `/app/logs`
- `Dockerfile` 使用 Alpine、多阶段构建和 Java 21
- 当前仓库默认配置了国内镜像源：
  - Alpine 使用清华镜像
  - Maven 使用阿里云镜像

如果你在海外环境构建镜像，可以按需调整 [Dockerfile](./Dockerfile) 和 [settings.xml](./settings.xml)。

## 项目结构

```text
.
├─ src/main/java/com/databasemcp
│  ├─ mcp        # MCP 工具注册与调用适配
│  ├─ web        # REST 接口
│  ├─ service    # 元数据查询、分页查询、SQL 执行、健康检查
│  ├─ db         # JDBC URL、连接池、数据库访问
│  ├─ config     # YAML 配置加载
│  └─ util       # SQL 校验与标识符处理
├─ config.example.yaml
├─ docker-compose.yml
├─ Dockerfile
└─ README.md
```
