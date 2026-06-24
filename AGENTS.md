# AGENTS.md — Aethel 项目总纲

> ⚠️ **任何 AI 助手开始工作前，必须先通过本文件确定你正在协助哪位开发者，然后只读取该开发者的必读文件。**
> 所有 AI 行为约束详见 **`docs/VIBE_CODING_RULES.md`**（🏛️ 约定性文档，非经讨论不得修改）。

---

## 📖 你必须先读（所有 AI 助手通用）

按以下顺序执行：

```
1️⃣ 阅读本文件（AGENTS.md）→ 了解项目概览和当前阶段
2️⃣ 阅读 docs/VIBE_CODING_RULES.md → 了解行为约束
3️⃣ 阅读 docs/DEVELOPMENT_LOG.md → 了解跨 Session 开发进度和决策记录
4️⃣ 阅读 docs/版本2.0优化方案.md → 了解完整优化方案和实施指南
5️⃣ git branch --show-current → 确认当前分支
6️⃣ git status → 确认不在冲突中
7️⃣ 开始工作
```

> 注：历史 3-Agent 并行调度方案已完成并归档到 `docs/archive/`。只有用户明确要求恢复多人并行调度时，才需要读取对应归档文件。

---

## 📂 项目文档总览

所有项目文档存放在 `docs/` 目录下：

### 当前核心文件（必读）

| 文件 | 作用 | 更新规则 |
|------|------|:--------:|
| `docs/版本2.0优化方案.md` | **版本2.0完整优化方案 + 实施指南（🔄 动态）** | 每次重大调整后更新 |
| `docs/差距分析报告.md` | **需求 vs 实现逐项对照（🔄 动态）** | 每次重大功能新增后同步 |
| `docs/DEVELOPMENT_LOG.md` | 跨 Session 开发进度与决策日志（🔄 动态） | 每次 Session 后追加 |
| `docs/VIBE_CODING_RULES.md` | AI 行为约束（🏛️ 约） | 讨论后改 |
| `backend/src/main/resources/db/schema.sql` | **数据库建库脚本（完整镜像，新装用这个）** | mysqldump 重新导出时更新 |
| `backend/src/main/resources/db/migration.sql` | **数据库增量迁移（已有库升级用）** | 每次表结构变更时追加 |

### 通用参考文件（需要时可查阅）

| 文件 | 作用 | 更新规则 |
|------|------|:--------:|
| `docs/《以太伙伴 Aethel》软件需求规格说明书 3745fa5e3c0480248e89deacff16bc37.md` | 需求定义（🏛️ 约） | 讨论后改 |
| `docs/《以太伙伴 Aethel》软件设计文档 3725fa5e3c0480f4bb67d22f2a851efc.md` | 架构设计（🏛️ 约） | 讨论后改 |
| `docs/技术栈与敏捷开发方案.md` | 技术选型（🏛️ 约） | 讨论后改 |
| `docs/当前API接口总览.md` | 当前 Vue 版本联调速查（🔄 动态） | API 变更后同步 |
| `docs/答辩文档.md` | 展示与答辩材料（🔄 动态） | 展示口径变化后同步 |

### 历史归档文件（需要追溯时可查）

| 文件 | 作用 | 更新规则 |
|:-----|:------|:---------|
| `docs/archive/3-Agent并行开发调度方案.md` | 12 项同步链路修复的历史并行调度方案 | 归档 |
| `docs/archive/人员A任务清单.md` / `docs/archive/人员B任务清单.md` | 早期两人分工任务清单 | 归档 |
| `docs/archive/人员A接口文档.md` / `docs/archive/人员B接口文档.md` | 早期分模块接口文档 | 归档 |

> 💡 **熟记**：每次会话开始必须先读 `docs/DEVELOPMENT_LOG.md`，了解当前进度、分工和重点方向后再开始工作。

---

## Project Overview

**项目名称**: 《以太伙伴 Aethel》
**项目类型**: 课设展示项目
**开发模式**: Vibe Coding
**项目状态**: 🟢 功能完整 — 基础功能 + 产品形态对齐阶段核心功能均已实现

**核心愿景**: 一个"有记忆、会成长、可组队"的 AI 伙伴，以长期目标规划为核心，自由装配个性化助学 Agent 的智能成长工作台。

> **以太随行，目标渐明。**

### 当前阶段定位

```
第一阶段（已完成）: 基础功能开发
  后端全套 API + 前端 14 页面 + 执行工具（番茄钟/Todo/日历）

第二阶段（已完成）: 产品形态对齐 ✅
  分层记忆系统 + 对话→规划一体化 + Agent 信息包自动导出/导入 + 置信度校正

第三阶段（未开始）: 体验增强
  番茄钟助理小窗 + 成就系统 + 日历拖拽 + 关键节点主动推送
```

## Tech Stack

### 后端
- **语言**: Java 17 | **框架**: Spring Boot 3.2+
- **ORM**: MyBatis Plus 3.5+ | **数据库（开发）**: MySQL 8.0 | **数据库（部署）**: PostgreSQL 15+
- **认证**: Spring Security + JWT | **API文档**: Springdoc OpenAPI
- **大模型**: OkHttp → DeepSeek API | **端口**: 8080

### 前端
- **框架**: Vue 3 (Vite) | **语言**: JavaScript (ES Module)
- **状态管理**: Pinia | **路由**: Vue Router 4
- **样式**: Tailwind CSS 3 | **构建**: Vite 5
- **端口**: 5173（开发）

### 部署
- 前端: Vercel（免费）| 后端: Railway（免费）| 数据库: Railway PostgreSQL

## Current Focus

**当前活跃工作：第二阶段收口后的体验增强与文档同步**。详见 `docs/DEVELOPMENT_LOG.md` Session 28+。

第二阶段（产品形态对齐）**核心功能已全部实现**。详见 `docs/版本2.0优化方案.md` 和 `docs/差距分析报告.md`。

### 核心完成状态

```
第二阶段完成度：~95% ✅
  ├─ 分层记忆系统（user_profiles + System Prompt + 自笔记）        ✅
  ├─ 对话→规划一体化（对话生成/确认规划）                          ✅
  ├─ Agent 信息包导出/导入（export/import API + 前端UI）           ✅
  ├─ 定制 Agent 简报同步（agent_reports表 + 生成/同步/列表UI）     ✅
  ├─ 置信度 + 用户校正（ConfidenceBadge + CorrectionModal）        ✅
  ├─ 12 项同步链路修复（Todo→日历→番茄钟→AI全链路）               ✅
  ├─ 变更日志系统（task_change_log 独立表）                        ✅
  ├─ 零封监测 + 跨周期对比                                        ✅
  ├─ 苏格拉底式冷启动（socraticSteps 多轮引导）                   ✅
  ├─ 多模型切换（用户自定义 API Key/地址/模型）                    ✅
  ├─ 数据库优化（索引 + N+1 消除 + JSON类型 + 字段清理）          ✅
  ├─ 日报总结流程（完整决策树6分支+Skill Prompt+⑧⑨⑩）            ✅
  └─ 前端 Vue 3 迁移（14 页面 + 全部组件 + 仪表盘重构）           ✅
```

### 第三阶段（待开始）方向

```
体验增强（8 项，建议优先级排序）:
  ├─ 🟡 番茄钟助理小窗 — 专注时呼出Agent悬浮窗
  ├─ 🟡 成就系统 — 里程碑推送通知
  ├─ 🟡 日历拖拽交互 — 拖拽调时间，触发AI询问
  ├─ 🟡 关键节点主动干预 — AI主动推送提醒卡片
  ├─ 🟡 调整后质量检查 — AI检查调整后规划是否平衡
  ├─ 🟡 默声陪伴模式 — 番茄钟极简文字加油
  ├─ 🔵 长期知识库（向量检索）— 全量历史向量化存储
  └─ 🔵 意图路由器 — 按用户输入分发Agent
```

详细差距分析见 `docs/差距分析报告.md`。


```

## Architecture

### 后端结构（当前完整状态）
```
backend/
├── pom.xml                              # Maven依赖（Spring Boot 3.2.5 / MyBatis Plus 3.5.5 / JWT / OkHttp）
└── src/main/java/com/aethel/
    ├── AethelApplication.java           # Spring Boot入口
    ├── controller/                      # 13 个控制器（全部已实现）
    │   ├── AuthController.java          #   注册/登录
    │   ├── AgentController.java         #   AI对话
    │   ├── AgentManageController.java   #   定制Agent CRUD
    │   ├── PlanningController.java      #   规划获取/阶段与任务 CRUD
    │   ├── AgentReportController.java   #   定制 Agent 报告
    │   ├── DashboardController.java     #   仪表盘指标聚合
    │   ├── ReportsController.java       #   日/周/月报告 + 调整模式分析
    │   ├── CalendarController.java      #   日历阶段/里程碑/每日任务
    │   ├── MemoryController.java        #   最近对话历史
    │   ├── TimerController.java         #   番茄钟
    │   ├── TodoController.java          #   待办清单
    │   ├── StatsController.java         #   统计数据
    │   └── ApiKeyController.java        #   API Key管理
    ├── service/                         # 15 个服务
    │   ├── AuthService.java
    │   ├── LLMService.java              #   DeepSeek API 调用
    │   ├── PlanningService.java         #   规划生成/确认/版本管理
    │   ├── AgentService.java            #   定制Agent CRUD
    │   ├── AgentReportService.java      #   定制Agent报告状态流转
    │   ├── MemoryService.java           #   对话记忆 + System Prompt 聚合
    │   ├── InfoPackageUpdateService.java #   信息包完整更新与审查
    │   ├── TaskAggregationService.java  #   Todo/日历/日报/Prompt 共用任务合成
    │   ├── TaskChangeLogService.java    #   手动变更日志
    │   ├── DashboardService.java        #   7项核心指标聚合
    │   ├── ReportsService.java          #   报告 + AI洞察
    │   ├── CalendarService.java
    │   ├── TimerService.java
    │   ├── TodoService.java
    │   └── StatsService.java
    ├── mapper/                          # 15 个 Mapper
    ├── entity/                          # 15 个实体（User/Plan/PlanPhase/PlanTask/TaskChangeLog/Agent等）
    ├── dto/request/                     # 12 个 Request DTO
    ├── dto/response/                    # ApiResponse + ChatResponse
    ├── config/                          # SecurityConfig / CorsConfig / JwtAuthFilter / MyBatisPlusConfig
    └── util/                            # JwtUtil
```

### 前端结构（当前完整状态 — Vue 3）
```
frontend-vue/
├── package.json                    # Vue 3 + Vite + Pinia + Tailwind
├── vite.config.js                  # Vite 配置 + API 代理
├── tailwind.config.js              # Tailwind 配置
├── postcss.config.js               # PostCSS 配置
└── src/
    ├── main.js                     # Vue 应用入口
    ├── App.vue                     # 根组件（AuthInitializer + <router-view>）
    ├── api/
    │   └── index.js                # 统一API封装（Token管理+401拦截+字段转换）✅
    ├── router/
    │   └── index.js                # 14 条路由 + 导航守卫 ✅
    ├── store/
    │   └── index.js                # Pinia：ThemeStore + AuthStore + ConversationStore ✅
    ├── assets/
    │   └── globals.css             # Tailwind 指令 + 全局基础样式
    ├── utils/
    │   └── helpers.js              # getLocalDateStr() 工具函数
    ├── components/
    │   ├── AppLayout.vue           # 全局布局壳
    │   ├── Sidebar.vue             # 侧边导航（含定制Agent展开列表）
    │   ├── TopBar.vue              # 顶栏
    │   ├── AuthInitializer.vue     # 认证状态恢复
    │   ├── ConversationList.vue    # 对话列表浮动面板
    │   └── SettingsMenu.vue        # 设置菜单
    └── views/                      # 14 个页面 ✅ 全部对接真实API
        ├── Dashboard.vue           # 首页仪表盘（7项指标+饼图+效率日历+甘特图）
        ├── Chat.vue                # AI对话（冷启动+日报+规划确认）
        ├── Planning.vue            # 我的规划（阶段卡片+CRUD+NEW标记）
        ├── Calendar.vue            # 同步日历（里程碑高亮+每日任务CRUD）
        ├── Timer.vue               # 番茄钟（开始/暂停/完成+Todo列表）
        ├── Todos.vue               # 待办清单（分级+时间加权进度+每日重复）
        ├── Agents.vue              # 定制Agent列表（创建卡片+编辑+报告）
        ├── AgentChat.vue           # 定制Agent对话（多会话+角色模板）
        ├── Reports.vue             # 数据报告（日/周/月+AI洞察）
        ├── Profile.vue             # 个人中心（信息包+置信度校正）
        ├── Settings.vue            # 设置（API Key+模型切换）
        ├── Tools.vue               # 工具总览
        ├── Login.vue               # 登录
        └── Register.vue            # 注册
```

## API Conventions

- Base URL: `http://localhost:8080/api`（开发）
- 响应格式: `{"code": 200, "message": "string", "data": {}}`
- 认证: `Authorization: Bearer {token}`
- 前端统一通过 `frontend-vue/src/api/index.js` 调用

## Common Commands

```bash
# 后端
cd backend && mvn spring-boot:run              # 启动
cd backend && mvn compile                      # 编译
cd backend && mvn test                         # 测试

# 前端
cd frontend-vue && npm run dev                 # 启动
cd frontend-vue && npm run build               # 构建

# 数据库
docker run -d --name postgres-aethel -e POSTGRES_PASSWORD=postgres -p 5432:5432 postgres:15
psql -h localhost -U postgres -d postgres -f backend/src/main/resources/db/schema.sql
```

## Current Development Roadmap

### 已完成 ✅
- 后端全部 API（16+ 端点）
- 前端全部 14 页面（均已对接真实 API）
- 执行工具（番茄钟/Todo/日历）
- 调整闭环（意图推测+确认+采纳/拒绝+版本管理）
- 日/周/月报告系统 + AI 洞察
- 仪表盘（7 项核心指标 + 可视化）
- 认证系统（注册/登录/JWT/路由守卫）
- 定制 Agent CRUD

### 当前开发阶段 🟢 — 第二阶段核心功能完整，第三阶段待开始（2026-06-12）

> **状态更新**：第二阶段（产品形态对齐）核心功能已全部实现。日报总结流程已追加。
> 完成内容：分层记忆系统、对话→规划一体化、Agent信息包导出/导入、置信度+校正、
> 定制Agent简报同步、12项同步链路修复、变更日志系统、零封监测、数据库优化、日报总结。
> 详见 `docs/差距分析报告.md` 逐项对照。

```
已完成 12 项 Fix:

第一批（链路打通）:
  ✅ Fix 1: Todo 新建传 due_date（前端日期选择器）
  ✅ Fix 2: 番茄钟加载全部来源 Todo（source=all）
  ✅ Fix 3: daily_recurring 支持忽略（任务完成标记）
  ✅ Fix 4: 日历增删改当天任务（弹窗 CRUD）
  ✅ Fix 5: 日历响应结构统一（字段对齐）
  ✅ Fix 6: 手动变更注入 System Prompt（读 task_change_log）

第二批（AI 感知增强）:
  ✅ Fix 7: 本周执行数据注入 Prompt
  ✅ Fix 8: 自笔记机制（每5条消息+≥2h）
  ✅ Fix 9: 手动编辑新增 taskCategory 选择器
  ✅ Fix 10: weekly 任务按计划接入日历

第三批（功能补全）:
  ✅ Fix 11: 对话标题自动生成（首消息截取20字）
  ✅ Fix 12: Agent 报告管道联通（syncToProfile）

新增功能:
  ✅ task_change_log 独立变更日志表（替代旧 adjustments 审计）
  ✅ 全量任务状态注入 System Prompt（进行中阶段展示每日任务+完成状态+里程碑）
  ✅ 日历删除每日任务弹窗（单日/后续所有）
  ✅ 日期时区修复（getLocalDateStr替代toISOString）
  ✅ SQL列名错误修复（created_at→completed_at）
  ✅ Mapper @Param 全面补全
  ✅ null安全处理（safeList+try-catch兜底）
```

### 数据库优化（Session 12+13 完成 ✅）
```
索引优化:
  ✅ idx_todos_user_due (user_id, due_date) — Todo日期范围查询
  ✅ idx_messages_user_conv_created (user_id, conversation_id, created_at) — 对话列表加速
  ✅ idx_completions_user_date (user_id, completion_date) — 完成记录查询加速
  ✅ idx_plan_tasks_phase_category (phase_id, task_category) — 任务分类查询加速

N+1消除:
  ✅ CalendarService: 3650次SQL → 2次（批量查询+内存Map）
  ✅ MemoryService: 28次SQL → 2次（批量查询+内存聚合）

表结构优化:
  ✅ 统一 type→task_category，废弃 type 字段（兼容保留）
  ✅ 9个JSON字段 TEXT→JSON（strength_tags/weakness_tags/risk_factors/changes等）
  ✅ 删除零引用废弃列（exam_subjects, change_log）

Bug修复:
  ✅ Dashboard 500: ROW_NUMBER()+ONLY_FULL_GROUP_BY冲突 → DISTINCT子查询解决
  ✅ DashboardServiceTest: 3个预先存在测试→全部通过（27/27）
```

### 后续方向
- **第三阶段（体验增强）**: 番茄钟助理小窗 / 成就系统 / 日历拖拽 / 关键节点主动推送
- 详细差距分析见 `docs/差距分析报告.md`

### 优化方案和差距分析
- `docs/版本2.0优化方案.md` — 完整优化方案和实施指南
- `docs/差距分析报告.md` — 需求 vs 实现逐项对照

## Git Workflow

> 详细规范见 `docs/VIBE_CODING_RULES.md` §2、§3、§6、§8

- 主分支: `main` | 开发主线: `develop`
- 当前功能分支: `feature`
- 提交格式: `<type>(<scope>): <subject>`

## Critical Integration Points

1. **JWT认证**: 已完整实现（register + login + JWT + SecurityConfig + CorsConfig）
2. **数据库表**: 当前 15 张核心表已全部建好（users/user_profiles/plans/plan_phases/plan_tasks/task_change_log/task_completions/agents/agent_reports/chat_messages/timers/pomodoro_records/todos/daily_reports/user_api_keys）。历史 16 张口径包含已废弃移除的 adjustments 表。
3. **API 基础 URL**: `http://localhost:8080/api`，响应格式 `{"code": 200, "message": "string", "data": {}}`
4. **前端基础设施**: `api/index.js`（Token 管理 + 401 拦截 + snake_case ↔ camelCase 转换）、`store/index.js`（ThemeStore + AuthStore + ConversationStore）、`router/index.js`（14 条路由 + 导航守卫）
5. **数据库**: 开发环境 MySQL 8.0（localhost:3306/aethel），部署待配 PostgreSQL

## Environment Variables

```yaml
DEEPSEEK_API_KEY:     # DeepSeek API密钥
JWT_SECRET:           # JWT密钥（默认: aethel-secret-key-for-jwt-token-2026-06-04）
SPRING_DATASOURCE_URL:      # 数据库连接（默认: jdbc:mysql://localhost:3306/aethel）
SPRING_DATASOURCE_USERNAME: # 数据库用户名（默认: root）
SPRING_DATASOURCE_PASSWORD: # 数据库密码（默认: 123456）
```


