# 搭把手 · 互帮互助平台（Helping-Platform）

> 有急难，身边帮。基于地理位置概念与智能匹配理念的 Web 社区互助平台。

本仓库为课程项目，由 **Spring Boot 后端**、**Vue 3 前端** 与 **本地 AI 服务** 三部分组成：

| 目录 | 说明 | 技术栈 |
| --- | --- | --- |
| [`helpinghand/`](./helpinghand) | 后端服务（认证注册、用户、任务、智能匹配、订单、评价、消息、无障碍免登录发布、管理后台接口） | Java 17 / Spring Boot 3.3 / MySQL 8.0 / MyBatis-Plus / Maven |
| [`helpinghand-platform/`](./helpinghand-platform) | 前端界面（用户端 + 管理端 + 视障免登录发布视图；暖色拼贴视觉、中英文 i18n、全站移动端适配） | Vue 3.5 / Vite / TypeScript / Element Plus / Pinia / ECharts / vue-i18n |
| [`ai_service/`](./ai_service) | 本地 AI 微服务：文本/音频语种识别（LID）、FunASR 语音识别、Ollama 客服封装，仅监听本机 | Python 3 / FastAPI / FunASR / wav2vec2 / Ollama |

## 核心特性

- **暖色拼贴视觉**：奶油纸 / 牛皮纸底、陶土红主操作、深棕描边、硬偏移阴影，结合票根 / 便签 / 胶带 / 印章元素；设计令牌统一在 `helpinghand-platform/src/assets/styles/tokens.scss`。
- **本地 AI 全链路**：文本 LID + wav2vec2 声学 LID（支持录音与上传音频）、FunASR 本地语音识别、Ollama Qwen3 流式客服；不启用 Whisper 或云端兜底。
- **无障碍**：登录页视障人士免登录入口 `/accessible/publish`；高对比大字号独立发布页、键盘焦点环、屏幕阅读器播报、44px 触控目标与 `prefers-reduced-motion`。
- **移动端适配**：主断点 `max-width: 768px`；移动端顶部栏改为侧边抽屉导航，固定客服全屏化，全部用户端页面无横向滚动；桌面端（>768px）布局、样式与交互保持原样。
- **中英文 i18n**：导航、表单、AI 状态、无障碍发布页均支持中英文切换。

## 快速开始

### 0. 一键启动（推荐，Windows）

项目根目录自带启动/停止脚本，会清理上次残留进程、检查/重建后端 jar、依次拉起 **本地 AI 服务（8000）+ 后端（8081）+ 前端（5174）** 并做健康检查 + 代理自检：

| 文件 | 用途 |
| --- | --- |
| `start.bat` | **双击启动**（AI 8000 + 后端 8081 + 前端 5174，并自动打开浏览器） |
| `stop.bat` | **双击停止** AI / 后端 / 前端 |
| `start.ps1` | 实际逻辑（支持参数，便于命令行 / CI 使用） |

```powershell
.\start.bat                    # 等同双击：起 AI + 后端 + 前端，并打开 http://localhost:5174
.\start.bat -NoBrowser         # 不自动开浏览器
.\start.bat -NoAI              # 只起后端 + 前端，不启动本地 AI 服务
.\start.bat -Mode jar          # 直接用已打包 jar 启动（最快，适合演示）；-Mode dev 则用 mvn spring-boot:run
.\start.bat -Rebuild           # 先 mvn clean package -DskipTests，再用 jar 启动
.\start.bat -Restart           # 先停止再重新启动（加载最新后端 jar 与前端代码）
.\start.bat -BackendPort 8090 -FrontendPort 5175 -AiPort 8010   # 端口冲突时手动指定
.\start.bat -Status            # 查看 AI / 后端 / 前端运行状态
.\start.bat -Stop              # 停止（等价 stop.bat）
```

- AI 服务默认 `127.0.0.1:8000`：若已有健康的 `helpinghand-ai-service` 在运行则直接复用；被其他程序占用时自动尝试 `8010` 并同步后端 `AI_BASE_URL`。Python 默认 `D:\Anaconda\envs\SDXX\python.exe`，可用 `-PythonExe` 覆盖；
- 端口冲突自动顺延：后端 `8081 → 8090 → 8091 → 8082`，前端 `5174 → 5175 → 5176 → 5177`，并同步前端代理目标 `VITE_PROXY_TARGET`；
- `-Mode auto`（默认）会检查 `target\helpinghand-1.0.0.jar`：缺失、不是完整可执行 jar、或 `src\main` / `pom.xml` 比 jar 新时自动执行 `mvn clean package -DskipTests` 重新打包；没有 Maven 时回退到现有 jar 并给出提示；
- 只结束命令行中包含 `helpinghand` / `ai_service` / `uvicorn main:app` 的进程，**不会误杀 8080 上的其他项目或 5173 上的旧 Vite**；
- 日志：`logs\backend.log`、`logs\frontend.log`、`logs\ai.log`；运行信息：`logs\run.json`（记录三端端口与 PID，供 `-Status` / `-Stop` 精确使用）；
- 启动后入口：`http://localhost:5174/` 未登录自动跳转 `/login`，视障人士免登录发布页为 `http://localhost:5174/accessible/publish`；本地 AI 健康检查 `http://127.0.0.1:8000/health`；
- 手机访问：手机与电脑连接**同一 Wi-Fi**，打开启动日志/状态里打印的 `http://<电脑局域网IP>:5174/`（当前机器为 `http://10.215.98.81:5174/`）；手机上的 `localhost` 指向手机自身，不能用来访问电脑。Vite 已监听 `0.0.0.0`，后端 CORS 已允许 `10.x / 172.x / 192.168.x` 局域网来源；若校园网开启了 AP 隔离，可改用电脑开热点让手机连接后再访问。手机端会自动启用抽屉导航与单列布局；
- 启动时会探测 `GET /api/auth/session` 确认后端已包含最新登录守卫与视障发布接口；若后端源码有更新，使用 `-Restart` 或 `-Rebuild` 让新代码生效。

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

### 4. 启动本地 AI 服务（视障语音发布 / 语种识别 / 固定客服）

一键脚本默认已拉起 `ai_service`（`127.0.0.1:8000`，统一提供 LID 语种识别 + FunASR 语音识别 + Ollama 客服封装）。单独调试时：

```powershell
ai_service\scripts\start_all.bat    # 或 start_all.ps1
ai_service\scripts\check_env.bat    # 依赖 / 模型 / Ollama / 端口自检
```

本地能力与模型：

- **文本 LID**：`POST /api/lid`，经后端 `/api/lid/recognize` 代理；
- **声学 LID**：`POST /api/lid/audio`，使用 `models/w2v_base_lid15_v2/ckpt_best.pt`（wav2vec2-base + mean pooling + GELU + 15 语种闭集），经后端 `/api/lid/recognize-audio` 代理；支持前端录音与上传音频；
- **语音识别**：FunASR 本地模型，仅使用本地模型，不启用 Whisper 或其他备用 ASR；
- **固定客服**：Ollama `127.0.0.1:11434` 上的 Qwen3，经后端 `/api/customer-service/chat` 以 SSE 流式返回。

详细配置、接口格式与模型说明见 [`ai_service/README.md`](./ai_service/README.md)。AI 服务只监听本机，前端始终通过后端 `/api` 代理访问，不直接连接 8000。

## 移动端适配

- 主断点：`max-width: 768px`；桌面端（>768px）保持原有布局、样式和交互不变。
- 导航：移动端精简为紧凑 Header（44px 汉堡按钮、品牌、语言切换、个人中心 / 登录），点击后从左侧滑出抽屉菜单；支持遮罩 / Esc / 路由跳转关闭、焦点陷阱、滚动锁、`prefers-reduced-motion`。
- 页面：首页单列堆叠、贴纸卡不再遮挡智能匹配按钮；悬赏筛选与表单全宽；我的任务改用移动卡片列表；详情弹窗与描述列表在窄屏重排；固定客服全屏并适配软键盘与安全区；视障专用发布页保持高对比大字号。
- 已验证视口：`320 / 360 / 375 / 390 / 414 / 430 / 768`，以及桌面端 `1280 / 1440 / 1920`；用户端全部页面无页面级横向滚动，中英文切换正常。

## 演示账号

| 账号 | 密码 | 说明 |
| --- | --- | --- |
| demo | 123456 | 普通用户 |
| admin | admin123 | 平台运营，可进入管理后台 |

## 文档

- 后端详细说明（接口、匹配算法、订单流转、数据约定）：见 [`helpinghand/README.md`](./helpinghand/README.md)
- 前端页面清单、设计规范与联调约定：见 [`helpinghand-platform/README.md`](./helpinghand-platform/README.md)
