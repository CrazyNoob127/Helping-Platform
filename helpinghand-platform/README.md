# 搭把手 · 互帮互助平台（第一阶段：UI 视觉设计与整体布局）

> 有急难，身边帮。
> 基于地理位置概念与智能匹配理念的 Web 互助平台前端概念展示系统，采用现代 SaaS 产品视觉语言。

## 技术栈

| 分类 | 选型 |
| --- | --- |
| 框架 | Vue 3.5（Composition API + `<script setup>`） |
| 构建 | Vite |
| 语言 | TypeScript（strict + noUnusedLocals） |
| UI 组件 | Element Plus 2.9（中文语言包） |
| 路由 | Vue Router 4 |
| 状态 | Pinia |
| 请求 | Axios（已封装实例与拦截器，接口层预留） |
| 图表 | ECharts 5 + vue-echarts（按需注册） |
| 样式 | SCSS（设计令牌 + 全局样式 + scoped 组件样式） |

## 启动说明

```bash
# 1. 安装依赖（已安装可跳过）
npm install

# 2. 启动开发服务器，默认 http://localhost:5174（原 5173 已被其他实例占用）
npm run dev

# 3. 生产构建（含 vue-tsc 类型检查）
npm run build

# 4. 预览构建产物
npm run preview
```

端口与后端地址集中在 `.env.development` 管理，`vite.config.ts` 只读取变量、不写死：

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `VITE_API_BASE_URL` | `/api` | 业务代码请求前缀，经 Vite 代理转发，保持接口路径结构不变 |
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

- `/login` 左右分栏登录页，品牌视觉区 + 登录/注册弹窗（同页切换模式），表单校验、密码显隐、注册成功自动登录；未登录访问受保护页面会保留来源地址，登录后回跳。

### 无障碍免登录发布（独立视图，高对比 + 屏幕阅读器播报）

| 路由 | 页面 | 说明 |
| --- | --- | --- |
| `/accessible/publish` | AccessiblePublish | 免登录发布求助：语音转写（FunASR）+ 语种识别（LID）辅助填写，表单校验、匿名凭证订阅、被接取声音/视觉提醒、按凭证查询状态；含跳转登录页入口与残障辅助说明 |

### 用户端（顶部导航布局）

| 路由 | 页面 | 说明 |
| --- | --- | --- |
| `/home` | Home | 欢迎区、今日平台数据、快速操作、服务分类、附近悬赏、热门任务、互助动态、公告 |
| `/tasks` | TaskHall | 分类导航、搜索、区域/紧急程度筛选、排序、任务卡片、分页、详情弹窗 |
| `/publish` | PublishTask | 分区表单 + 右侧悬赏预览卡片，提交后写入本地 store 并跳转「我的任务」 |
| `/matching` | Matching | 任务选择、范围滑块、候选人数、五阶段匹配动画、推荐用户卡片与三维评分 |
| `/my-tasks` | MyTasks | 全部 / 我发布的 / 我承接的 / 待接单 / 进行中 / 已完成，支持完成与放弃 |
| `/messages` | Messages | 会话列表、消息分类、未读标记、聊天窗口、快捷回复 |
| `/profile` | Profile | 资料卡、数据统计、基本资料编辑、技能标签、历史任务、收到的评价 |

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

## 目录结构

```
src/
├─ api/                 # Axios 接口层（request 实例 + 拦截器 + 各模块接口）
│  ├─ request.ts        # 统一响应体 ApiResult、token 注入、401 处理、mock 回落开关
│  ├─ auth.ts / session # 登录 / 注册 / 登出 / 会话校验
│  ├─ task.ts / admin.ts / match.ts / order.ts / message.ts / evaluation.ts / user.ts / overview.ts
│  ├─ asr.ts / lid.ts   # 语音识别、语种识别（经后端代理访问本地 AI 服务）
│  ├─ support.ts       # 固定客服面板（Ollama）
│  └─ accessible.ts      # 无障碍免登录发布 / 状态订阅
├─ i18n/                # 中英文国际化：locales（zh-CN / en-US）+ 按模块拆分的文案
├─ admin/               # 管理端 7 个页面
├─ assets/styles/       # tokens.scss（设计令牌）、global.scss、reset.scss、a11y.scss、i18n.scss
├─ components/
│  ├─ common/           # AppLogo / PageHeader / StatisticCard / StatusTag / TaskCard
│  │                    # UserCard / MatchScore / EmptyState / ConfirmDialog / VoiceRecordButton
│  ├─ accessible/       # AccessibleEntryLink（登录页无障碍入口）
│  └─ layout/           # UserNavbar / AdminSidebar / AdminHeader
├─ layouts/             # UserLayout / AdminLayout
├─ mock/                # admin / tasks / matching / messages / home 模拟数据
├─ router/index.ts      # 全量路由 + 登录守卫（含会话校验、站内回跳）+ 页面标题
├─ stores/              # user（localStorage 持久化）、task
├─ types/common.ts      # StatItem 等共用类型
├─ utils/               # icons / echarts / a11y / audioRecorder / audioUpload / lidFormat
│                       # lang-tags / locale-format / alertSound（被接取提示音）/ redirect（站内跳转校验）
└─ views/               # 登录注册页、用户端 7 页、管理端 7 页、accessible 免登录发布视图
```

## 设计规范

- 品牌色：主色 `#2563EB`、深色 `#1D4ED8`、浅色 `#60A5FA`；功能色 成功 `#10B981`、警告 `#F59E0B`、危险 `#EF4444`。
- 中性色：页面底色 `#F8FAFC`、卡片 `#FFFFFF`、边框 `#E2E8F0`、主文字 `#1E293B`、次文字 `#64748B`。
- 字号层级、间距、圆角（6 / 8 / 10 / 14 / 18）、阴影统一收敛在 `assets/styles/tokens.scss`，并映射 Element Plus 主题变量。
- 布局宽度：用户端内容最大宽度 1440px，管理端 1680px；侧边栏 232px，收起 72px。
- 适配目标：1920×1080 / 1440×900 / 1366×768，≤1280px 自动收窄侧边栏与间距，≤1180px 图表与卡片改为单列。

## 接口联调约定

1. `.env.example` 提供 `VITE_API_BASE_URL`、`VITE_USE_MOCK`、`VITE_DEV_PORT`、`VITE_PROXY_TARGET` 等变量，复制为 `.env.local` 后按需修改。
2. `src/api/*` 为各模块接口封装；默认 `VITE_USE_MOCK=false` 直连后端，后端未启动时 `USE_MOCK` 为真的模块回落到 `src/mock/*` 演示数据。
3. 后端统一返回 `{ code, message, data }`，`code !== 0` 视为业务失败；401 自动清理登录态并跳转登录页。
4. 切换 mock：把 `.env.development` 的 `VITE_USE_MOCK` 改为 `true` 即可离线演示；恢复联调改回 `false`。

## 本阶段未完成 / 后续计划

- 已接入 Spring Boot 后端（MySQL），后端未启动时页面按 `USE_MOCK` 开关回落到 `src/mock` 演示数据；部分前端交互状态仍保存在本地 store / sessionStorage。
- 未做实名认证、真实地图/GPS、支付、短信与第三方登录（按概念展示要求关闭）。
- 智能匹配为规则加权打分（距离 / 技能 / 评价 / 完成率 / 空闲），非机器学习模型。
- 未做代码分割优化，后续可对 Element Plus 与 ECharts 做进一步按需拆分。
- 前端未做单元测试与 E2E 自动化测试。
