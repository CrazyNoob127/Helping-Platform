# 搭把手 · 互帮互助平台（Helping-Platform）

> 有急难，身边帮。基于地理位置概念与智能匹配理念的 Web 社区互助平台。

本仓库为课程项目，包含 **Spring Boot 后端** 与 **Vue 3 前端** 两部分：

| 目录 | 说明 | 技术栈 |
| --- | --- | --- |
| [`helpinghand/`](./helpinghand) | 后端服务（认证、用户、任务、智能匹配、订单、评价、消息、管理后台接口） | Java 17 / Spring Boot 3.3 / MySQL 8.0 / MyBatis-Plus / Maven |
| [`helpinghand-platform/`](./helpinghand-platform) | 前端界面（用户端 + 管理端） | Vue 3.5 / Vite / TypeScript / Element Plus / Pinia / ECharts |

## 快速开始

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
# 接口地址 http://localhost:8080/api/...
# 接口文档 http://localhost:8080/swagger-ui.html
```

### 3. 启动前端

```bash
cd helpinghand-platform
npm install
npm run dev          # http://localhost:5173
```

开发模式下前端通过 Vite 代理把 `/api` 转发到 `http://localhost:8080`。

## 演示账号

| 账号 | 密码 | 说明 |
| --- | --- | --- |
| demo | 123456 | 普通用户 |
| admin | admin123 | 平台运营，可进入管理后台 |

## 文档

- 后端详细说明（接口、匹配算法、订单流转、数据约定）：见 [`helpinghand/README.md`](./helpinghand/README.md)
- 前端页面清单、设计规范与联调约定：见 [`helpinghand-platform/README.md`](./helpinghand-platform/README.md)
