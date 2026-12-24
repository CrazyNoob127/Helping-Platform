# 搭把手 · 互帮互助平台（Helping-Platform）

> 有急难，身边帮。基于地理位置概念与智能匹配理念的 Web 社区互助平台。

本仓库为课程项目，包含 **Spring Boot 后端** 与 **Vue 3 前端** 两部分：

| 目录 | 说明 | 技术栈 |
| --- | --- | --- |
| [`helpinghand/`](./helpinghand) | 后端服务（认证、用户、任务、智能匹配、订单、评价、消息、管理后台接口） | Java 17 / Spring Boot 3.3 / MySQL 8.0 / MyBatis-Plus / Maven |
| [`helpinghand-platform/`](./helpinghand-platform) | 前端界面（用户端 + 管理端） | Vue 3.5 / Vite / TypeScript / Element Plus / Pinia / ECharts |

## 快速开始

### 0. 一键启动（推荐，Windows）

项目根目录自带启动脚本，会自动选端口、清理上次残留进程、拉起前后端并做健康检查 + 代理自检：

| 文件 | 用途 |
| --- | --- |
| `start.bat` | **双击启动**（后端 8081 + 前端 5174，并自动打开浏览器） |
| `stop.bat` | **双击停止**前后端 |
| `start.ps1` | 实际逻辑（支持参数，便于命令行 / CI 使用） |

```powershell
.\start.bat                    # 等同双击：起后端+前端，并打开 http://localhost:5174
.\start.bat -NoBrowser         # 不自动开浏览器
.\start.bat -Mode jar          # 直接用已打包 jar 启动（最快，适合演示）；-Mode dev 则用 mvn spring-boot:run
.\start.bat -Rebuild           # 先 mvn clean package -DskipTests，再用 jar 启动
.\start.bat -BackendPort 8090 -FrontendPort 5175    # 端口再冲突时手动指定
.\start.bat -Status            # 查看当前运行状态
.\start.bat -Stop              # 停止（等价 stop.bat）
```

- 端口冲突自动顺延：后端 `8081 → 8090 → 8091 → 8082`，前端 `5174 → 5175 → 5176 → 5177`，并同步前端代理目标 `VITE_PROXY_TARGET`；
- 只结束命令行中包含 `helpinghand` 的进程，**不会误杀 8080 上的其他项目或 5173 上的旧 Vite**；
- 日志：`logs\backend.log`、`logs\frontend.log`；运行信息：`logs\run.json`（供 `-Status` / `-Stop` 精确使用）。

### 1. 初始化数据库

```bash
cd helpinghand
mysql -uroot -p --default-character-set=utf8mb4 < sql/schema.sql
mysql -uroot -p --default-character-set=utf8mb4 < sql/data.sql
```

数据库连接配置见 `helpinghand/src/main/resources/application.yml`，可用环境变量 `DB_USERNAME` / `DB_PASSWORD` 覆盖默认账号密码。

### 2. 启动后端

```bash
cd helpinghand
mvn spring-boot:run
# 端口变更：原 8080 已被其他服务占用，现默认 8081
# 接口地址 http://localhost:8081/api/...
# 接口文档 http://localhost:8081/swagger-ui.html
```

端口由 `application.yml` 的 `server.port: ${SERVER_PORT:8081}` 控制，可用环境变量或启动参数覆盖：

```bash
# 方式一：环境变量
SERVER_PORT=8090 mvn spring-boot:run          # Windows PowerShell: $env:SERVER_PORT=8090; mvn spring-boot:run
# 方式二：启动参数（8081 再被占用时的备选）
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8090
java -jar target/helpinghand-1.0.0.jar --server.port=8090
```

### 3. 启动前端

```bash
cd helpinghand-platform
npm install
npm run dev          # http://localhost:5174（原 5173 已被占用）
```

开发模式下前端通过 Vite 代理把 `/api` 转发到 `http://localhost:8081`；端口与代理目标都由 `.env.development` 的 `VITE_DEV_PORT` / `VITE_PROXY_TARGET` 控制，业务代码始终只请求 `/api`。

```bash
# 5174 仍被占用时的备选
npm run dev:5175                    # 固定 5175，占不到就报错
# 或改 .env.development 的 VITE_DEV_PORT=5175
```

## 演示账号

| 账号 | 密码 | 说明 |
| --- | --- | --- |
| demo | 123456 | 普通用户 |
| admin | admin123 | 平台运营，可进入管理后台 |

## 文档

- 后端详细说明（接口、匹配算法、订单流转、数据约定）：见 [`helpinghand/README.md`](./helpinghand/README.md)
- 前端页面清单、设计规范与联调约定：见 [`helpinghand-platform/README.md`](./helpinghand-platform/README.md)
