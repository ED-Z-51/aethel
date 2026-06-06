# 🤖 3-Agent 并行开发调度方案

> **用途**：协调3个 AI Agent 并行开发规划Agent模块，理清依赖关系，避免资源争抢
> **更新规则**：🔄 动态文档，每次调整分工时更新
> **适用范围**：人员A（规划Agent模块）的3个AI助手

---

## 1. 总体依赖关系

```
                    ┌─────────────────────┐
                    │  api.ts 补充类型定义   │ ← 轻量、无依赖，可先做
                    └──────────┬──────────┘
                               │
┌─────────────────┐            │
│  Auth 前端页面   │ ← 无依赖   │
│  (login/register)│  (后端已就绪)│
└────────┬────────┘            │
         │                     │
         │  ┌──────────────────▼──────────────────┐
         │  │  Plan 实体 + 数据库表 + Mapper        │ ← 前置准备
         │  └──────────────────┬──────────────────┘
         │                     │
         │  ┌──────────────────▼──────────────────┐
         │  │  LLMService (DeepSeek 集成)           │ ← ⭐ 核心瓶颈
         │  │  (chat / generate / adjust 共用)      │    几乎所有功能依赖它
         │  └──────────────────┬──────────────────┘
         │                     │
         │  ┌──────────────────┼──────────┬───────────┐
         │  │                  │          │           │
         │ ┌─▼────────┐  ┌────▼───┐  ┌───▼────┐  ┌──▼─────┐
         │ │ Agent    │  │Planning│  │Dashboard│  │ 前端    │
         │ │ ·chat    │  │·generate│  │·metrics │  │ 对接    │
         │ │          │  │·current │  │·reports │  │ 真实API │
         │ │          │  │·adjust  │  │·calendar│  │        │
         │ └──────────┘  └────────┘  └─────────┘  └────────┘
         │
    ┌────▼──────────────┐
    │ AuthStore 路由守卫  │
    │ (先登录才能访问)    │
    └───────────────────┘
```

---

## 2. Phase 划分

### Phase 1：前置基础（完全可并行）

| Agent | 任务 | 依赖 | 预估 | 产出文件 |
|:-----:|:----|:----:|:----:|---------|
| **A** | ① 创建 `feature/agent-planning` 分支 | 无 | 5min | 分支 |
| | ② Plan 实体 + plans 表 + Mapper | 无 | 30min | `Plan.java`, `PlanMapper.java`, `schema.sql` |
| | ③ Agent 实体 + agents 表 + Mapper | 无 | 20min | `Agent.java`, `AgentMapper.java` |
| | ④ application.yml 配置 DeepSeek 密钥 | 无 | 10min | `application.yml` |
| | ⑤ api.ts 补充 Agent/Planning/Dashboard 等类型 | 无 | 20min | `api.ts` |
| **B** | ① Auth 前端页面（login / register） | 无（后端已就绪） | 1h | `auth/login/page.tsx`, `auth/register/page.tsx` |
| | ② layout.tsx 接入 AuthStore.restoreSession | 无 | 15min | `layout.tsx` |
| | ③ 路由守卫（未登录跳转 /auth） | 依赖 ① ② | 20min | middleware 或 layout |
| **C** | ① LLMService.java（DeepSeek API 集成） | 无 | 1h | `LLMService.java` |
| | ② AgentController（POST /api/agent/chat） | 依赖 LLMService | 30min | `AgentController.java` |
| | ③ ChatRequest / ChatResponse DTO | 无 | 15min | DTO 文件 |

> **Phase 1 完成标志**：后端能对话 ✅ 前端能登录 ✅ 基础链路通了

---

### Phase 2：核心业务（部分可并行）

| Agent | 任务 | 依赖 | 预估 | 产出文件 |
|:-----:|:----|:-----|:----:|---------|
| **A** | ① PlanningService + PlanningController（generate-plan） | Plan 实体 + LLMService | 1.5h | `PlanningService.java`, `PlanningController.java` |
| | ② PlanningController（GET /api/plans/current） | Plan 实体 | 0.5h | 同上 |
| | ③ 前端 `/chat` 对接真实 API | AgentC 的 chat 接口 | 1h | `chat/page.tsx` |
| **B** | ① 规划调整系列（adjust / accept / reject / intention） | LLMService + Planning | 2h | `PlanningController.java` 补充 |
| | ② 前端 `/planning` 对接真实 API | 后端规划接口 | 1.5h | `planning/page.tsx` |
| **C** | ① DashboardController（GET /api/dashboard/metrics） | Planning + Stats | 1h | `DashboardController.java` |
| | ② ReportsController（daily / adjustment-patterns） | Planning + Stats | 1h | `ReportsController.java` |
| | ③ CalendarController（GET /api/calendar/phases） | Planning | 0.5h | `CalendarController.java` |

---

### Phase 3：收尾联调

| Agent | 任务 |
|:-----:|:----|
| **A** | ① 前端首页 / reports / calendar 对接真实 API |
| | ② 记忆系统（GET /api/memory/recent） |
| **B** | ① 定制 Agent CRUD（后端 + 前端） |
| | ② 番茄钟关联规划任务 |
| **C** | ① 整体联调测试 |
| | ② Bug 修复 |
| | ③ 文档同步（任务清单、接口文档、DEVELOPMENT_LOG） |

---

## 3. 关键依赖标注

```
LLMService ←— 被 AgentC.chat / generate-plan / adjust / intention 共用
     ↑         ↑ 是 Phase 1 核心瓶颈，优先让 AgentC 完成
     |
Plan Entity ←— 被 PlanningService / Dashboard / Reports / Calendar 共用
     ↑         ↑ AgentA 优先做，Phase 1 完成
     |
Auth Page  ←— 前端入口，不登录进不去
     ↑         ↑ AgentB 优先做，Phase 1 完成
```

### 提醒
- **共享模块修改**（api.ts / types.ts / store.ts）必须通知其他 Agent
- 每个 Phase 完成后建议暂停确认，再进入下个 Phase
- 若某个 Agent 阻塞（如 LLMService 延迟），可先切换到无依赖的任务

---

## 4. 进度跟踪表

| Phase | 任务 | 负责人 | 状态 | 完成日期 | 分支 |
|:-----:|:----|:-----:|:----:|:--------:|:----:|
| **1** | 创建功能分支 | 管理 | ✅ | 2026-06-05 | `feature/agent-*` 三个分支 |
| | Plan 实体 + plans 表 + Mapper | Agent A | ✅ | 2026-06-05 | `feature/agent-planning` |
| | Agent 实体 + agents 表 + Mapper | Agent A | ✅ | 2026-06-05 | `feature/agent-planning` |
| | application.yml 配置 | Agent C | ✅ | 2026-06-05 | `feature/agentc-planning` |
| | api.ts 补充类型 | Agent A | ✅ | 2026-06-05 | `feature/agent-planning` |
| | Auth 前端页面 | Agent B | ✅ | 2026-06-05 | `feature/agentb-planning` |
| | LLMService 集成 | Agent C | ✅ | 2026-06-05 | `feature/agentc-planning` |
| | AgentController + Chat DTO | Agent C | ✅ | 2026-06-05 | `feature/agentc-planning` |
| **2** | PlanningService + generate-plan | Agent A | ✅ | 2026-06-05 | `feature/agent-planning` |
| | GET /api/plans/current | Agent A | ✅ | 2026-06-05 | `feature/agent-planning` |
| | 前端 /chat 对接 | Agent A | ✅ | 2026-06-05 | `feature/agent-planning` |
| | 规划调整系列 | Agent B | ⏳ | | |
| | 前端 /planning 对接 | Agent B | ✅ | 2026-06-05 | `feature/agentb-planning` |
| | DashboardController | Agent C | ✅ | 2026-06-05 | `feature/agentc-planning` |
| | ReportsController | Agent C | ✅ | 2026-06-05 | `feature/agentc-planning` |
| | CalendarController | Agent C | ✅ | 2026-06-05 | `feature/agentc-planning` |
| **3** | 前端首页 / reports / calendar 对接 | Agent A | ✅ | 2026-06-05 | `feature/agent-planning` |
| | 对话页接入记忆系统 | Agent A | ✅ | 2026-06-05 | `feature/agent-planning` |
| | 定制 Agent CRUD | Agent B | ✅ | 2026-06-05 | `feature/agentb-planning` |
| | 番茄钟关联规划任务 | Agent A/B | ✅ | 2026-06-05 | `feature/agent-planning` |
| | 路由守卫 middleware | ED-Z-51 | ✅ | 2026-06-06 | `feature/agent-manager-planning` |
| | 整体联调 + Bug修复 | 全员 | ⏳ | | |
| | 文档同步 | 全员 | ⏳ | | |
