# 搭把手 · 互帮互助平台（前端）

> 有急难，身边帮。基于地理位置概念与智能匹配理念的 Web 社区互助平台。
> 视觉采用**暖色拼贴主义**（奶油纸 / 牛皮纸底、陶土红主操作、深棕描边、硬偏移阴影、票根 / 便签 / 胶带 / 印章），并完成全站移动端适配与无障碍支持。

## 技术栈

| 分类 | 选型 |
| --- | --- |
| 框架 | Vue 3.5（Composition API + `<script setup>`） |
| 构建 | Vite 6 |
| 语言 | TypeScript（strict + noUnusedLocals） |
| UI 组件 | Element Plus 2.9（暖色主题变量映射） |
| 路由 / 状态 | Vue Router 4 / Pinia |
| 国际化 | vue-i18n（zh-CN / en-US，按模块拆分文案） |
| 请求 | Axios（统一响应体解包、token 注入、401 处理） |
| 图表 | ECharts 5 + vue-echarts（按需注册，管理端使用） |
| 样式 | SCSS：设计令牌 + 全局基线 + 拼贴样式 + 无障碍 + 组件 scoped |

## 核心特性

- **本地 AI 接入**：语种识别（LID，文本 + 上传音频 / 录音）、FunASR 本地语音识别、Ollama Qwen3 流式客服。前端始终请求后端 `/api` 代理，不直接连接 AI 服务，也不启用 Whisper 等外部兜底。
- **固定客服面板**：消息页提供不可删除的「平台客服」固定会话；支持文本、录音、上传音频 → FunASR 转写 + 声学 LID → Ollama 流式回复，可停止生成、重试、清空历史。
- **无障碍**：登录页提供视障人士免登录发布入口 `/accessible/publish`；高对比深色大字号视图、键盘焦点环、屏幕阅读器状态播报、44px 触控目标、`prefers-reduced-motion` 与 200% 缩放支持。
- **移动端**：主断点 `max-width: 768px`，移动端顶部栏改为抽屉导航；桌面端（>768px）保持原布局与交互不变。
- **中英文 i18n**：导航、表单、AI 状态、无障碍发布页等均支持中英文切换，窄屏英文文案实测无横向溢出。

## 启动说明

```bash
# 1. 安装依赖（已安装可跳过）
npm install

# 2. 启动开发服务器，默认 http://localhost:5174
npm run dev

# 3. 生产构建（含 vue-tsc 类型检查）
npm run build

# 4. 预览构建产物
npm run preview
```

端口与后端地址集中在 `.env.development` / `.env.local` 管理，`vite.config.ts` 只读取变量、不写死：

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `VITE_API_BASE_URL` | `/api` | 业务代码请求前缀，经 Vite 代理转发，保持接口路径结构不变 |
| `VITE_USE_MOCK` | `false` | 是否回落到 `src/mock` 演示数据（离线演示时可设 `true`） |
| `VITE_DEV_PORT` | `5174` | 前端开发端口（原 5173） |
| `VITE_PROXY_TARGET` | `http://localhost:8081` | 代理目标，对应后端 `server.port`（原 8080） |

```bash
# 端口继续冲突时的备选
npm run dev:5175     # 固定 5175（strictPort，占不到会直接报错）
# 或修改 .env.development 中的 VITE_DEV_PORT；后端换端口时同步改 VITE_PROXY_TARGET
```

演示账号：`demo` / `123456`（登录页提供「一键填入」）；`admin` / `admin123` 可进入管理后台。登录页同时提供注册入口，注册成功后自动登录。视障用户可不经登录直接进入 `/accessible/publish` 发布求助。

## 页面清单

### 登录 / 注册

- `/login` 左右分栏登录页：品牌拼贴视觉区 + 登录/注册弹窗（同页切换模式，从右至左弹出）、表单校验、密码显隐、演示账号一键填入；移动端精简为紧凑顶栏，弹窗宽度贴合视口并内部滚动；视障人士免登录入口保持首屏可达。

### 无障碍免登录发布（独立视图，高对比 + 屏幕阅读器播报）

| 路由 | 页面 | 说明 |
| --- | --- | --- |
| `/accessible/publish` | AccessiblePublish | 免登录发布求助：录音 / 上传音频 → FunASR 转写 + 声学 LID 识别语种；支持语音、键盘与屏幕阅读器播报，匿名凭证订阅、被接取声音/视觉提醒、按凭证查询状态；含返回登录页入口 |

### 用户端（顶部导航 + 移动端抽屉导航）

| 路由 | 页面 | 说明 |
| --- | --- | --- |
| `/home` | Home | 欢迎区、平台数据、快速操作、附近悬赏、热门任务、互助动态、平台公告；中部圆形「一键智能匹配」入口，匹配时后台调用真实匹配接口并展示实际候选人数 |
| `/tasks` | TaskHall | 分类导航、搜索、区域/紧急程度筛选、排序、沟通语言筛选、任务卡片、分页、详情弹窗（含 LID 输入） |
| `/publish` | PublishTask | 分区表单 + 悬赏预览卡片；沟通语言支持自填标签、文本 LID、录音/上传音频 LID 与 FunASR 语音输入；提交后写入任务并跳转「我的任务」 |
| `/matching` | Matching | 任务选择、语言与分类偏好、范围滑块、候选人数、五阶段匹配动画、推荐用户卡片与三维评分；从首页「查看匹配结果」进入时通过会话快照直接展示首页本次匹配的任务、条件与候选人，快照缺失或接口失败时自动按同条件补跑 |
| `/my-tasks` | MyTasks | 全部 / 我发布的 / 我承接的 / 待接单 / 进行中 / 已完成，支持完成、放弃、联系与详情；移动端使用任务卡片列表替代宽表格 |
| `/messages` | Messages | 会话列表、消息分类、搜索、未读标记、聊天窗口、快捷回复；固定「平台客服」入口与全屏客服面板（桌面端为右下角悬浮面板） |
| `/profile` | Profile | 资料卡、数据统计、基本资料编辑、技能与沟通语言标签、历史任务、收到的评价 |

### 管理端（侧边栏布局）

| 路由 | 页面 | 说明 |
| --- | --- | --- |
| `/admin/dashboard` | Dashboard | 5 张统计卡 + 任务趋势折线 / 分类饼图 / 完成情况条形图（ECharts）+ 最新任务 + 快捷入口 |
| `/admin/users` | UserManage | 用户统计、搜索筛选、表格、详情弹窗、冻结/恢复账号 |
| `/admin/tasks` | TaskManage | 悬赏列表、分类/状态/紧急程度筛选、详情弹窗、关闭悬赏 |
| `/admin/orders` | OrderManage | 订单统计、筛选、详情弹窗（状态步骤条）、标记完成 |
| `/admin/matches` | MatchManage | 匹配调度概览与权重说明、匹配记录、候选用户排序详情、重新匹配 |
| `/admin/reviews` | EvaluationManage | 评价卡片流、星级筛选、评价详情核验 |
| `/admin/settings` | Settings | 平台基础信息、三维匹配权重（合计 100% 校验）、消息通知开关、演示说明 |

用户端右上角头像菜单包含「管理端（演示）」入口，可与管理端互相跳转。

## 响应式与移动端适配

- **断点策略**：主断点 `max-width: 768px`；复用并补充 `900 / 640 / 480 / 360px` 子断点。所有移动端覆盖均写在媒体查询内，桌面端（>768px）不命中。
- **移动导航**：`UserNavbar` 在移动端渲染紧凑 Header（44px 汉堡按钮、品牌、语言切换、个人中心/登录入口），点击后从左侧滑出 `MobileNavDrawer`（宽度 `min(82vw, 320px)`，高度 `100dvh`）。支持遮罩 / Esc / 关闭按钮 / 路由跳转关闭、焦点陷阱与返回、body 滚动锁；`matchMedia` 监听断点，resize 到桌面端自动关闭并清理状态。
- **全局基线**（`assets/styles/global.scss`）：输入框字号 ≥16px 防 iOS 聚焦缩放；Element Plus 按钮、分页、chip、弹窗、描述列表移动端覆盖；`viewport-fit=cover` 与 `env(safe-area-inset-*)` 安全区；长文本 `overflow-wrap: anywhere`。
- **逐页适配**：
  - 首页：Hero 单列堆叠；贴纸卡改为正常文档流不再遮挡匹配按钮；飘动纸条在窄屏隐藏；雷达环缩小；统计数字恢复为 3 列 / 2 列网格。
  - 登录页：移动顶栏；弹窗 `min(420px, 100vw - 24px)` 内部滚动；关闭按钮与模式切换 ≥44px。
  - 悬赏 / 发布：表单控件 100% 宽、标签自动换行；提交 / 重置按钮末尾全宽；LID / FunASR 工具栏窄屏纵向堆叠。
  - 我的任务：≤768px 隐藏宽表格，改为任务卡片列表（数据与操作不变）；详情弹窗全宽内部滚动。
  - 我的消息 / 固定客服：移动端单列；客服面板全屏 `100vw × 100dvh`，通过 `visualViewport` 同步高度与偏移，软键盘弹出时输入栏可见；上传 / 录音 / 发送按钮 ≥44px。
  - 我的任务 / 悬赏详情弹窗：描述列表改为纵向标签-值布局；分页换行并隐藏跳页输入。
  - 视障发布页：保持高对比大字号、单列大按钮，语音按钮全宽。
- **已验证视口**：移动端 `320 / 360 / 375 / 390 / 414 / 430 / 768`，桌面端 `1280 / 1440 / 1920`；用户端全部页面与登录页无页面级横向滚动；320px 英文界面抽查通过；桌面端无移动 Header / 抽屉 DOM，原有导航与首页双栏布局保持不变。

## 目录结构

```text
src/
├─ api/                 # Axios 接口层（request 实例 + 拦截器 + 各模块接口）
│  ├─ request.ts        # 统一响应体 ApiResult、token 注入、401 处理、mock 回落开关
│  ├─ auth.ts / session # 登录 / 注册 / 登出 / 会话校验
│  ├─ task.ts / admin.ts / match.ts / order.ts / message.ts / evaluation.ts / user.ts / overview.ts
│  ├─ asr.ts / lid.ts   # 语音识别、文本/音频语种识别（经后端代理访问本地 AI 服务）
│  ├─ support.ts        # 固定客服面板（Ollama 流式）
│  └─ accessible.ts     # 无障碍免登录发布 / 状态订阅
├─ i18n/                # locales（zh-CN / en-US）+ modules 按页面拆分的文案
├─ admin/               # 管理端 7 个页面
├─ assets/styles/       # tokens.scss、global.scss、collage.scss、a11y.scss、i18n.scss、reset.scss
├─ components/
│  ├─ common/           # AppLogo / PageHeader / StatisticCard / StatusTag / TaskCard / UserCard
│  │                    # MatchScore / EmptyState / ConfirmDialog / VoiceRecordButton / LangTagInput / LangTags
│  ├─ home/             # MatchCore（圆形智能匹配 / 雷达环 / 任务纸条）
│  ├─ message/          # SupportEntry / SupportPanel / SupportBubble
│  ├─ reward/           # LangRecognizer / RecognizedNote
│  ├─ accessible/       # AccessibleEntryLink（登录页无障碍入口）
│  └─ layout/           # UserNavbar / MobileNavDrawer / AdminSidebar / AdminHeader
├─ layouts/             # UserLayout / AdminLayout
├─ mock/                # admin / tasks / matching / messages / home 模拟数据
├─ router/index.ts      # 全量路由 + 登录守卫（含会话校验、站内回跳）+ 页面标题
├─ stores/              # user（localStorage 持久化）、task、support 等
├─ types/common.ts      # StatItem 等共用类型
├─ utils/               # icons / echarts / a11y / audioRecorder / audioUpload / lidFormat
│                       # lang-tags / locale-format / alertSound / redirect
└─ views/               # 登录注册页、用户端 7 页、管理端 7 页、accessible 免登录发布视图、ErrorPage
```

## 设计规范

- **视觉体系**：暖色拼贴 / 手账剪报。奶油纸 `#fffdf7`、页面底 `#f4e9d7`、牛皮纸 `#fbf4e6`；主操作陶土红 `#c0492a`（配 `#fff8ec` 文字对比度约 4.68:1）；深棕描边与文字 `#2a1b12`；辅助色为暖橄榄绿、芥末黄与砖红。
- **拼贴元素**：票根 CTA、便签、胶带、印章、拍立得、硬偏移阴影（`4px 4px 0 #2a1b12`）；均为轻量装饰，移动端自动收缩或隐藏，不遮挡核心操作。
- **设计令牌**：颜色、字号、间距、圆角、阴影统一收敛在 `assets/styles/tokens.scss`，并映射 Element Plus 主题变量。
- **无障碍**：焦点可见环（`--focus-ring` / `--focus-ring-inverse`）、44px 最小触控目标（`--tap-min`）、`prefers-reduced-motion` 降级、`prefers-contrast` / `forced-colors` 支持、屏幕阅读器专用文本与状态播报。
- **布局**：用户端内容最大宽度 1440px，管理端 1680px；桌面端顶部导航高度 68px；≤1280px 收窄间距与双栏，≤900px 改单列，≤768px 使用移动 Header + 抽屉导航。

## 接口联调约定

1. `.env.example` 提供 `VITE_API_BASE_URL`、`VITE_USE_MOCK`、`VITE_DEV_PORT`、`VITE_PROXY_TARGET` 等变量，复制为 `.env.local` 后按需修改。
2. `src/api/*` 为各模块接口封装；默认 `VITE_USE_MOCK=false` 直连后端，后端未启动时按模块回落到 `src/mock/*` 演示数据。
3. 后端统一返回 `{ code, message, data }`，`code !== 0` 视为业务失败；401 自动清理登录态并跳转登录页。
4. 本地 AI 相关调用统一经后端代理：`/api/lid/recognize`（文本 LID）、`/api/lid/recognize-audio`（音频 LID）、`/api/asr/transcribe`（FunASR）、`/api/customer-service/chat`（Ollama SSE 流式）。

## 后续计划 / 范围说明

- 管理后台目前面向桌面端使用，未纳入本轮移动端适配范围。
- 未做实名认证、真实地图/GPS、支付、短信与第三方登录（按概念展示要求关闭）。
- 智能匹配为规则加权打分（距离 / 技能 / 评价 / 完成率 / 空闲），非机器学习模型。
- 未做代码分割优化，后续可对 Element Plus 与 ECharts 做进一步按需拆分。
- 前端尚未接入单元测试与 E2E 自动化测试；当前通过 `npm run build`、浏览器多视口 DOM/溢出审计与截图回归验收。