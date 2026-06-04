# CLAUDE.md — Aethel 项目总纲

> ⚠️ **任何 AI 助手开始工作前，必须先通过本文件确定你正在协助哪位开发者，然后只读取该开发者的必读文件。**
> 所有 AI 行为约束详见 **`docs/VIBE_CODING_RULES.md`**（🏛️ 约定性文档，非经讨论不得修改）。

---

## 📖 你必须先读（所有 AI 助手通用）

按以下顺序执行：

```
1️⃣ 阅读本文件（CLAUDE.md）→ 确定你在帮人员A还是人员B
2️⃣ 阅读 docs/VIBE_CODING_RULES.md → 了解行为约束
3️⃣ 阅读你对应角色的【必读文件】
4️⃣ git branch --show-current → 确认当前分支
5️⃣ git status → 确认不在冲突中
6️⃣ 开始工作
```

---

## 📂 项目文档总览

所有项目文档存放在 `docs/` 目录下：

### 每位开发者的 AI 各自的「必读文件」

| 如果你在帮 → | 人员A 👤 | 人员B 👤 |
|--------------|----------|----------|
| **任务清单** | `docs/人员A任务清单.md` | `docs/人员B任务清单.md` |
| **接口文档** | `docs/人员A接口文档.md` | `docs/人员B接口文档.md` |
| **约束规范** | `docs/VIBE_CODING_RULES.md` ✅ | `docs/VIBE_CODING_RULES.md` ✅ |

### 通用参考文件（不是必读，但需要时可查阅）

| 文件 | 作用 | 更新规则 |
|------|------|:--------:|
| `docs/《以太伙伴 Aethel》软件需求规格说明书 3745fa5e3c0480248e89deacff16bc37.md` | 需求定义（🏛️ 约） | 讨论后改 |
| `docs/《以太伙伴 Aethel》软件设计文档 3725fa5e3c0480f4bb67d22f2a851efc.md` | 架构设计（🏛️ 约） | 讨论后改 |
| `docs/技术栈与敏捷开发方案.md` | 技术选型（🏛️ 约） | 讨论后改 |
| `docs/VIBE_CODING_RULES.md` | AI行为约束（🏛️ 约） | 讨论后改 |
| `docs/人员A任务清单.md` | 人员A任务（🔄 动态） | 自动更新 |
| `docs/人员B任务清单.md` | 人员B任务（🔄 动态） | 自动更新 |
| `docs/人员A接口文档.md` | 人员A接口（🔄 动态） | 自动更新 |
| `docs/人员B接口文档.md` | 人员B接口（🔄 动态） | 自动更新 |

> 💡 **约定**：你在人员A的电脑上工作，你的助理AI就只把人员A的文档作为"必读"；人员B的文档留着联调时参考即可。

---

## Project Overview

**项目名称**: 《以太伙伴 Aethel》
**项目类型**: 课设展示项目（1周开发）
**开发模式**: 敏捷开发 + 两人 Vibe Coding
**项目状态**: 开发中

**核心愿景**: 一个"有记忆、会成长、可组队"的 AI 伙伴，以长期目标规划为核心，自由装配个性化助学 Agent 的智能成长工作台。

## Tech Stack

### 后端
- **语言**: Java 17 | **框架**: Spring Boot 3.2+
- **ORM**: MyBatis Plus 3.5+ | **数据库**: PostgreSQL 15+
- **认证**: Spring Security + JWT | **API文档**: Springdoc OpenAPI
- **大模型**: OkHttp → DeepSeek API | **端口**: 8080

### 前端
- **框架**: Next.js 14 (App Router) | **语言**: TypeScript 5+
- **UI库**: shadcn/ui + Tailwind CSS | **状态管理**: Zustand
- **图表**: Recharts | **端口**: 3000

### 部署
- 前端: Vercel（免费）| 后端: Railway（免费）| 数据库: Railway PostgreSQL

## Team Structure

### 👤 人员A: 规划Agent模块（前后端）
- **后端**: 认证、规划Agent、记忆系统
- **前端**: 登录页、对话页、规划页
- **必读**: `docs/人员A任务清单.md` + `docs/人员A接口文档.md`

### 👤 人员B: 工具箱模块（前后端）
- **后端**: 番茄钟、统计数据、Todo
- **前端**: 首页、导航、番茄钟、看板、Todo
- **必读**: `docs/人员B任务清单.md` + `docs/人员B接口文档.md`

## Architecture

### 后端结构
```
backend/src/main/java/com/aethel/
├── AethelApplication.java          # Spring Boot入口
├── controller/                     # 控制器层
├── service/                        # 业务逻辑层
├── mapper/                         # 数据访问层
├── entity/                         # 实体类
├── dto/                            # 数据传输对象
│   ├── request/
│   └── response/
├── config/                         # 配置类
└── util/                           # 工具类
```

### 前端结构
```
frontend/
├── app/                            # Next.js App Router
│   ├── page.tsx                    # 首页（仪表盘）— 人员B
│   ├── chat/page.tsx               # AI对话 — 人员A
│   ├── planning/page.tsx           # 智能规划（含冷启动+调整）— 人员A
│   ├── reports/page.tsx            # 数据报告（含AI洞察）— 人员A
│   ├── calendar/page.tsx           # 同步日历（含阶段覆盖）— 人员A
│   ├── timer/page.tsx              # 番茄钟 — 人员B
│   ├── todos/page.tsx              # 待办清单 — 人员B
│   ├── agents/page.tsx             # 定制Agent — 人员B
│   ├── tools/page.tsx              # 工具总览 — 人员B
│   └── settings/page.tsx           # 设置 — 人员B
├── components/
│   ├── app-layout.tsx              # 全局布局
│   ├── sidebar.tsx                 # 侧边导航
│   ├── top-bar.tsx                 # 顶栏
│   ├── dashboard-metrics.tsx       # 仪表盘组件
│   ├── planning/                   # 规划专用组件 — 人员A
│   │   ├── onboarding-flow.tsx     #   冷启动引导
│   │   └── adjust-confirm-card.tsx #   调整确认卡片
│   └── theme-*.tsx                 # 主题相关
└── lib/
    ├── api.ts                      # 共同维护
    ├── types.ts                    # 共同维护
    └── store.ts                    # 全局状态
```

## API Conventions

- Base URL: `http://localhost:8080/api`（开发）
- 响应格式: `{"code": 200, "message": "string", "data": {}}`
- 认证: `Authorization: Bearer {token}`
- 前端统一通过 `frontend/lib/api.ts` 调用

## Common Commands

```bash
# 后端
cd backend && mvn spring-boot:run              # 启动
cd backend && mvn compile                      # 编译
cd backend && mvn test                         # 测试

# 前端
cd frontend && npm run dev                     # 启动
cd frontend && npx tsc --noEmit                # 类型检查
cd frontend && npm run build                   # 构建

# 数据库
docker run -d --name postgres-aethel -e POSTGRES_PASSWORD=postgres -p 5432:5432 postgres:15
psql -h localhost -U postgres -d postgres -f backend/src/main/resources/db/schema.sql
```

## Sprint Plan (1 Week)

| Sprint | 时间 | 交付物 |
|--------|------|--------|
| Sprint 1 | Day 1 | 登录功能 |
| Sprint 2 | Day 2-3 | AI对话 + 规划生成 + 番茄钟 |
| Sprint 3 | Day 3-4 | 看板 + 规划展示 |
| Sprint 4 | Day 4-5 | 完整流程联调 |

## Daily Rhythm

- 9:00-12:00: **独立开发**（各自）
- 14:00-16:00: **Vibe Coding联调**（两人一起）
- 16:00-18:00: 继续开发

## Git Workflow

> 详细规范见 `docs/VIBE_CODING_RULES.md` §2、§3、§6、§8

- 主分支: `main` | 开发主线: `develop`
- 功能分支: `feature/agent-*`（A）、`feature/tools-*`（B）
- 提交格式: `<type>(<scope>): <subject>`
- 每日联调时间合并到 `develop`

## Critical Integration Points

1. **JWT认证**: 人员A实现，两人共用
2. **users表**: 人员A维护，两人共享
3. **API联调**: 按接口文档约定的格式实现
4. **共享文件**: `api.ts` / `types.ts` / `store.ts` — 修改前通知对方

## Environment Variables

```yaml
DEEPSEEK_API_KEY:  # DeepSeek API密钥
JWT_SECRET:        # JWT密钥（默认: aethel-secret-key-for-jwt-token）
```