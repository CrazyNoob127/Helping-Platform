# 搭把手 · 互帮互助平台 —— Java 后端

面向课程演示的社区互助平台后端，配合 Vue 3 前端 `helpinghand-platform` 使用。

技术栈：Java 17 / Spring Boot 3.3 / MySQL 8.0 / MyBatis-Plus 3.5 / Maven / Lombok / Knife4j(OpenAPI)。

---

## 1. 目录说明

```
helpinghand
├── sql
│   ├── schema.sql          # 建库 + 9 张表
│   └── data.sql            # 演示数据（25 用户 / 42 任务 / 17 订单 / 8 匹配 / 12 评价 / 17 消息）
├── src/main/java/com/helpinghand
│   ├── HelpinghandApplication.java
│   ├── common        # 统一返回、分页、异常、Token 存储、ID 生成
│   ├── config        # 登录拦截器、Web 配置、OpenAPI
│   ├── controller    # 8 个模块接口
│   ├── service       # 业务与匹配算法
│   ├── mapper        # MyBatis-Plus Mapper
│   ├── entity        # 与数据表一一对应
│   └── dto           # 请求 / 响应对象
└── src/main/resources/application.yml
```

## 2. 环境要求

| 组件 | 版本 |
| --- | --- |
| JDK | 17+ |
| Maven | 3.6+ |
| MySQL | 8.0+ |

## 3. 初始化数据库

```bash
mysql -uroot -p --default-character-set=utf8mb4 < sql/schema.sql
mysql -uroot -p --default-character-set=utf8mb4 < sql/data.sql
```

也可以进入 mysql 客户端后执行 `source 绝对路径/schema.sql;`、`source 绝对路径/data.sql;`。

`schema.sql` 只建库（`CREATE DATABASE IF NOT EXISTS helpinghand`）并按表 `DROP TABLE IF EXISTS` 后重建，重复执行会把演示数据恢复到初始状态，不影响同实例上的其他库。

数据库连接在 `src/main/resources/application.yml`，默认 `root / 123456`，可用环境变量覆盖：

```bash
DB_USERNAME=root DB_PASSWORD=123456 mvn spring-boot:run
```

## 4. 启动后端

```bash
cd helpinghand
mvn spring-boot:run
```

启动成功后：

- 端口：默认 **8081**（原 8080 已被其他服务占用，见 `application.yml` 的 `server.port: ${SERVER_PORT:8081}`）
- 接口地址：`http://localhost:8081/api/...`
- 接口文档：`http://localhost:8081/swagger-ui.html`

端口冲突时的覆盖方式：

```bash
# 环境变量
SERVER_PORT=8090 mvn spring-boot:run
# 启动参数（推荐用于临时排查）
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8090
java -jar target/helpinghand-1.0.0.jar --server.port=8090
```

跨域白名单在 `application.yml` 的 `app.cors.allowed-origin-patterns` 中集中配置，已包含新前端端口 5174 与旧端口 5173。

打包运行：

```bash
mvn clean package -DskipTests
java -jar target/helpinghand-1.0.0.jar
```

## 5. 启动前端并联调

```bash
cd ../helpinghand-platform
npm install
npm run dev          # http://localhost:5174（原 5173 已被占用）
```

前端 `vite.config.ts` 从环境变量读取端口与代理目标：`VITE_DEV_PORT=5174`、`VITE_PROXY_TARGET=http://localhost:8081`（均在 `.env.development`），`.env.development` 中 `VITE_USE_MOCK=false`，因此开发模式直接读后端数据。接口前缀仍为 `/api`，业务代码不需要改任何地址。

演示账号：

| 账号 | 密码 | 说明 |
| --- | --- | --- |
| demo | 123456 | 陈晓明，普通用户 |
| admin | admin123 | 平台运营，可进管理后台 |
| 其他 23 个用户 | 123456 | 数据见 `sys_user` |

## 6. 接口一览

统一返回：`{ "code": 200, "message": "操作成功", "data": ... }`（业务失败返回对应 code，异常兜底 500）。

| 模块 | 主要接口 |
| --- | --- |
| 认证 `/api/auth` | `POST /login`、`POST /register`、`POST /logout`、`GET /session`（校验 token 是否有效，供前端路由守卫使用）、`GET /me` |
| 无障碍免登录发布 `/api/accessible`（公开，凭匿名凭证访问） | `POST /tasks`（免登录发布悬赏，返回一次性高熵匿名凭证）、`GET /tasks/{id}`（凭 `X-Anonymous-Credential` 头或 `credential` 参数查询被接取 / 状态流转；联系方式仅对凭证持有人返回） |
| 概览 `/api/overview`（公开，无需 token） | `GET ""` — 首页/登录页用的 `summary` 统计、`avgResponseMinutes`、`nearestDistanceKm`、`activities`（最新 4 条评价）、`announcements`（最新 3 条系统消息） |
| 用户 `/api/user` | `GET /list`、`GET /{id}`、`GET /me`、`PUT /{id}`、`GET /{id}/skills`、`GET /skills/all` |
| 任务 `/api/tasks`（兼容 `/api/task/*`） | `GET ""`（分页/分类/关键词/状态）、`GET /{id}`、`POST ""`、`PUT /{id}`、`DELETE /{id}`、`GET /my`、`GET /categories`、`GET /tags` |
| 智能匹配 `/api/match` | `POST /run`（对任务执行匹配）、`GET /records`（历史匹配记录） |
| 订单 `/api/order` | `GET /list`、`GET /{id}`、`POST /accept`、`POST /{id}/start`、`POST /{id}/submit`、`POST /{id}/confirm`、`POST /{id}/cancel`、`POST /task/{taskId}/submit`、`POST /task/{taskId}/cancel`、`GET /my` |
| 评价 `/api/evaluation` | `POST ""`、`GET /list`、`GET /user/{userId}`、`GET /all` |
| 消息 `/api/message` | `GET /conversations`、`GET /list`、`GET /unread-count`、`PUT /{conversationId}/read`、`PUT /read-all`、`POST /send` |
| 语音识别 `/api/asr`（代理本地 AI 服务） | `POST /transcribe`（multipart 上传音频，FunASR 转写） |
| 语种识别 `/api/lid`（代理本地 AI 服务） | `POST /recognize`（文本语种）、`POST /recognize-audio`（音频语种，声学模型 w2v_base_lid15_v2） |
| 固定客服 `/api/customer-service`（代理 Ollama） | `GET /history`、`DELETE /history`、`POST /chat`（SSE 流式对话：meta / status / delta / done / error） |
| 管理 `/api/admin` | `GET /dashboard`、`GET /users`、`PATCH /users/{id}/status`、`POST /users/{id}/notify`、`GET /tasks`、`PATCH /tasks/{id}/status`、`GET /orders`、`GET /matches`、`GET /evaluations`、`PATCH /evaluations/{id}/verify`、`GET /categories`、`GET /config`、`PUT /config`、`POST /password` |

登录后前端会把 token 放进 `Authorization: Bearer <token>`。未带 token 时后端回退到演示用户 `U2026001`，方便直接调试接口。

`GET /api/admin/dashboard` 除 `stats / trend / categoryStats / completionStats / latestTasks / orderStats / amount` 外，还返回 `summary`，供首页与驾驶舱直接展示：

```json
{
  "userCount": 25, "taskCount": 42, "recruitingCount": 22,
  "doingCount": 7, "completedCount": 11, "orderCount": 17,
  "completionRate": "26.2", "todayTaskCount": 0
}
```

其中 `completionRate` = 已完成任务 / 全部任务，`stats[].hint` 给出该卡的统计口径（如「近 7 天新增 38 条」）。

## 7. 智能匹配算法（模拟）

对某个任务，取所有可接单用户计算加权得分（权重是默认值，实际取自 `sys_config`，可在管理端「系统设置」里改，保存后立即生效）：

| 维度 | 权重 | 计算方式 |
| --- | --- | --- |
| 模拟距离 | 35% | `100 - 距离(km) × 22`，限制在 20~100 |
| 技能匹配 | 30% | 基础 40 + 任务分类一致 30 + 每命中一个标签/技能 25，上限 100 |
| 用户评价 | 15% | `评分 / 5 × 100` |
| 历史完成率 | 10% | 用户 `completed_rate` |
| 空闲状态 | 10% | 空闲 100，忙碌 55 |

总分为五项加权和，限制在 30~99，取前 8 名，附带推荐理由，并写入 `match_record` / `match_record_item`。

## 8. 订单状态流转

```
招募中 --接单--> 进行中 --开始--> 进行中 --提交--> 待处理 --确认--> 已完成
                                              └--取消--> 已取消（任务回到招募中）
```

服务端只允许对「招募中」的任务接单，重复接单、接自己的任务、接已完成/已关闭任务都会返回业务提示，前端直接展示 `message`。

## 8.1 无障碍免登录发布（/api/accessible）

面向视障用户的免登录发布入口，与登录体系互不干扰（`WebMvcConfig` 已将 `/api/accessible/**` 排除登录拦截器）：

- **匿名发布**：`POST /tasks` 不要求登录，任务以「匿名求助者」身份进入普通悬赏池，可被正常接单；标题 2–40 字、描述 5–500 字、地点必填，紧急程度限「普通 / 紧急」，沟通语言复用 `LangTags` 规范化校验（最多 5 个、单标签最多 16 字）。
- **一次性匿名凭证**：发布成功后生成 32 字节高熵随机凭证（Base64URL），仅在响应中返回一次；服务端只保存 `SHA-256(凭证)`，不存明文。查询状态必须携带凭证（`X-Anonymous-Credential` 头或 `credential` 参数），校验失败返回 403；联系方式只对凭证持有人返回，不出现在公开任务列表中。
- **基础限流**：`AccessibleRateLimiter` 按 IP + 全局维度做窗口限流（发布：每 IP 5 条 / 10 分钟、全局 80 条 / 10 分钟；查询：每 IP 240 次 / 分钟），超限返回 429 与重试秒数。
- **会话校验**：`GET /api/auth/session` 读取 `Authorization: Bearer <token>`，返回 `valid / userId / account / nickname / avatar / role`，供前端路由守卫在刷新页面、二次进入时确认登录态是否仍有效。

## 9. 数据一致性约定

- `sys_user.published_count`：发布任务 +1、删除任务 -1；`data.sql` 结尾还会按 `reward_task` 实际条数统一回填一次，保证「个人中心 / 用户管理」与任务列表口径一致。
- 任务地点使用 `社区 · 具体地址` 格式，后端取 `·` 前的前缀作为 `community`，方便按社区筛选与统计。
- 消息未读数 `GET /api/message/unread-count` 同时驱动消息中心与顶栏通知角标。

## 10. 前端数据来源（无写死演示数字）

| 页面位置 | 数据来源 |
| --- | --- |
| 登录页海报三张数据卡、便签、底部标签 | `GET /api/overview`：`summary.recruitingCount`、`avgResponseMinutes`、`summary.userCount`、`nearestDistanceKm` |
| 首页英雄区指标、附近距离、最新互助动态、平台公告 | 同上：`summary`、`nearestDistanceKm`、`activities`、`announcements` |
| 首页附近推荐 / 热门任务、悬赏大厅 | `GET /api/tasks` |
| 顶栏身份文案、个人中心角色/信用标签/加入天数/响应时间 | `GET /api/user/me`（`role`、`join_date`、`response_time`、`completed_rate`） |
| 个人中心信用等级 A/B/C | 由评分 + 完成率推导，非写死 |
| 智能匹配「上次匹配耗时」 | 前端计时 `POST /api/match/run` 的实际耗时 |
| 匹配管理页权重条、首选推荐占比、覆盖任务数 | 后端算法权重（35/30/15/10/10）与 `GET /api/admin/matches` 实时计算 |
| 发布页分类 / 区域 / 技能 / 可接单伙伴数 | `GET /api/tasks/categories`、`GET /api/user/list`、`GET /api/user/skills/all` |
| 管理后台驾驶舱、用户/任务/订单/匹配/评价列表 | `/api/admin/*` |

后端未启动时，页面上的这些数字显示为 `—` 或回退到 `src/mock` 的演示值，不会报错中断页面。

## 11. 管理端能力（全部落到 MySQL）

| 管理端功能 | 实现方式 |
| --- | --- |
| 数据驾驶舱指标 / 趋势 / 分类 / 最新任务 | `GET /api/admin/dashboard` 聚合 `sys_user`、`reward_task`、`task_order`、`user_evaluation` |
| 导出报表（驾驶舱、用户、悬赏、订单、评价、匹配） | 前端 `src/utils/csv.ts` 用当前列表数据生成真实 CSV（带 BOM，Excel 直接打开中文不乱码） |
| 用户管理「发送提醒」 | `POST /api/admin/users/{id}/notify` 写入 `sys_message`（会话 `SYS-<用户ID>`），用户端首页公告与消息中心可见 |
| 用户/任务状态调整 | `PATCH /api/admin/users/{id}/status`、`PATCH /api/admin/tasks/{id}/status` |
| 评价管理「标记已核验」 | `PATCH /api/admin/evaluations/{id}/verify`，写 `user_evaluation.verified = 1`，按钮变为「已核验」并禁用 |
| 系统设置（品牌信息 + 5 维权重 + 阈值 + 开关） | `GET/PUT /api/admin/config`，读写 `sys_config`；后端校验五个权重之和必须等于 100，匹配算法每次运行都从配置读权重 |
| 修改管理员密码 | `POST /api/admin/password`，校验原密码后更新当前登录用户的 `sys_user.password` |
| 顶栏身份 | 读取 `GET /api/user/me`，显示真实姓名与角色，不再是写死的「平台管理员」 |

`sys_config` 默认 16 项：`platformName / slogan / servicePhone / serviceEmail / serviceTime`、`weightDistance=35 / weightSkill=30 / weightRating=15 / weightCompleted=10 / weightIdle=10`、`matchThreshold=60`、`autoMatch / urgentFirst / messagePush / dailyReport / reviewAudit`。表不存在时后端用默认值兜底，`schema.sql` + `data.sql` 会建表并写入这 16 条。

