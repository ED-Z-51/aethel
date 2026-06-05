# 以太伙伴 Aethel

一个基于AI的个人规划助手系统，通过深度学习技术帮助用户制定和优化个人发展规划。

## 项目概述

**以太伙伴 Aethel** 定位为以长期目标规划为核心，可自由装配个性化助学 Agent 的智能成长工作台。核心愿景是打造一个 **"有记忆、会成长、可组队"** 的 AI 伙伴，与用户共同动态绘制并达成目标的路线图。名字取意"以太"之无处不在、轻盈无形，"伙伴"之温暖可靠、始终同行。

## 技术栈

### 后端
- Java 17 + Spring Boot 3.2+
- MyBatis Plus
- Spring Security + JWT
- OkHttp（调用DeepSeek API）

### 前端
- Next.js 14 + TypeScript
- shadcn/ui
- Zustand状态管理

## 项目结构

```
aethel-repo/
├── backend/                        # 后端服务（人员B完成）
│   ├── pom.xml                     # Maven依赖（Spring Boot 3.2+ / MyBatis Plus / JWT / OkHttp）
│   ├── mvnw.cmd                    # Maven Wrapper
│   └── src/main/java/com/aethel/
│       ├── AethelApplication.java  # Spring Boot入口
│       ├── config/                 # 安全/跨域/MyBatis配置
│       ├── controller/             # Auth / Timer / Stats / Todo
│       ├── service/                # 业务逻辑层
│       ├── mapper/                 # 数据访问层
│       ├── entity/                 # User / Timer / PomodoroRecord / Todo
│       ├── dto/request/            # 请求体DTO
│       ├── dto/response/           # ApiResponse通用响应
│       └── util/                   # JwtUtil
│
├── frontend/                       # 前端应用（10个页面全部完成）
│   ├── src/
│   │   ├── app/                    # Next.js App Router
│   │   │   ├── page.tsx            # 首页/看板 ✅ Mock → API就绪
│   │   │   ├── chat/page.tsx       # AI对话 ✅ Mock
│   │   │   ├── planning/page.tsx   # 智能规划 ✅ Mock
│   │   │   ├── reports/page.tsx    # 数据报告 ✅ Mock
│   │   │   ├── calendar/page.tsx   # 日历 ✅ Mock
│   │   │   ├── timer/page.tsx      # 番茄钟 ✅ 已对接API
│   │   │   ├── todos/page.tsx      # 待办清单 ✅ 已对接API
│   │   │   ├── agents/page.tsx     # 定制Agent ✅ Mock
│   │   │   ├── tools/page.tsx      # 工具总览 ✅ Mock
│   │   │   ├── settings/page.tsx   # 设置 ✅ Mock
│   │   │   └── auth/               # 认证页 ❌ 待开发
│   │   ├── components/             # 可复用组件
│   │   │   ├── app-layout.tsx / sidebar.tsx / top-bar.tsx
│   │   │   ├── theme-provider.tsx / theme-toggle.tsx
│   │   │   ├── dashboard-metrics.tsx / settings-menu.tsx
│   │   │   └── planning/           # 规划专用组件
│   │   └── lib/
│   │       ├── types.ts            # 类型定义 ✅ 完整
│   │       ├── store.ts            # Zustand（ThemeStore + UserStore）✅
│   │       ├── utils.ts            # 工具函数
│   │       └── api.ts              # API封装 ✅ 含自动snake_case↔camelCase
│   └── package.json
│
├── docs/                           # 项目文档
│   ├── VIBE_CODING_RULES.md        # AI行为约束
│   ├── 人员A任务清单.md               # 规划Agent模块
│   ├── 人员B任务清单.md               # 工具箱模块
│   ├── 人员A接口文档.md               # 认证/规划/报告等接口
│   ├── 人员B接口文档.md               # 工具箱接口
│   └── 技术栈与敏捷开发方案.md         # 技术选型
│
├── CLAUDE.md                       # AI助手项目总纲
└── README.md                       # 项目说明
```

## 核心功能

### 1. 认证模块
- 用户注册 (`POST /api/auth/register`)
- 用户登录 (`POST /api/auth/login`)

### 2. 规划Agent模块
- AI对话 (`POST /api/agent/chat`)
- 生成规划 (`POST /api/agent/generate-plan`)
- 获取当前规划 (`GET /api/plans/current`)

### 3. 规划调整（P1）
- 请求调整 (`POST /api/plans/adjust`)
- 采纳调整 (`POST /api/plans/adjust/accept`)

### 4. 记忆模块（P1）
- 获取最近对话 (`GET /api/memory/recent`)

## 环境配置

### 后端环境变量
在 `backend/src/main/resources/application.yml` 中配置：

```yaml
deepseek:
  api:
    key: ${DEEPSEEK_API_KEY}
    url: https://api.deepseek.com/v1/chat/completions

jwt:
  secret: ${JWT_SECRET:aethel-secret-key}
  expiration: 604800000
```

### 必需的环境变量
- `DEEPSEEK_API_KEY`: DeepSeek API密钥
- `JWT_SECRET`: JWT签名密钥（可选，默认值: aethel-secret-key）

## 快速开始

### 启动后端
```bash
cd backend
mvn spring-boot:run
```

### 启动前端
```bash
cd frontend
npm run dev
```

### 访问API文档
启动后端后访问：http://localhost:8080/swagger-ui.html

## 开发进度

### ✅ 已完成（人员B）

| 模块 | 说明 |
|------|------|
| ✅ 后端项目初始化 | Spring Boot 3.2+ / Maven / 全部依赖 |
| ✅ 数据库Schema | users / plans / timers / pomodoro_records / todos 表 |
| ✅ 用户认证 | register + login + JWT + SecurityConfig + CORS |
| ✅ 番茄钟 | 开始/暂停/恢复/完成 + 前面对接 |
| ✅ 统计数据 | 摘要统计 + 时间线分析 |
| ✅ Todo清单 | CRUD + 优先级/阶段/来源 + 前端对接 |
| ✅ 前端api.ts | 统一API封装 + Token管理 + 字段自动转换 |
| ✅ 前端store.ts | UserStore + Token 持久化 |
| ✅ 前端10页面UI | 全部搭建完毕，部分已对接真实API |

### 🔴 待开发（人员A）

| 模块 | 接口 | 优先级 |
|------|------|:------:|
| 🔴 LLMService | DeepSeek API集成 | P0 |
| 🔴 AI对话 | `POST /api/agent/chat` | P0 |
| 🔴 生成规划 | `POST /api/agent/generate-plan` | P0 |
| 🔴 获取规划 | `GET /api/plans/current` | P0 |
| 🔴 规划调整 | `POST /api/plans/adjust` + accept/intention/reject | P1 |
| 🔴 记忆系统 | `GET /api/memory/recent` | P1 |
| 🔴 仪表盘 | `GET /api/dashboard/metrics` | P1 |
| 🔴 日报 | `GET /api/reports/daily` + patterns | P1 |
| 🔴 日历阶段 | `GET /api/calendar/phases` | P1 |
| 🔴 前端认证页 | `/auth/login` + `/auth/register` | P0 |

## 协作说明

1. **JWT认证**: 人员B已实现认证后端，人员A直接使用
2. **users/plans表**: 人员B已建表，人员A在plans表基础上开发
3. **API联调**: 每日14:00-16:00进行vibe coding
4. **共同维护文件**:
   - `frontend/src/lib/api.ts` - API调用封装 ✅ 已由人员B完成
   - `frontend/src/lib/types.ts` - 类型定义 ✅ 完整
   - `frontend/src/lib/store.ts` - 全局状态 ✅ UserStore已就绪

## 参与贡献

1. Fork 本仓库
2. 新建 Feat_xxx 分支
3. 提交代码
4. 新建 Pull Request

## 特技

1. 使用 Readme\_XXX.md 来支持不同的语言，例如 Readme\_en.md, Readme\_zh.md
2. Gitee 官方博客 [blog.gitee.com](https://blog.gitee.com)
3. 你可以 [https://gitee.com/explore](https://gitee.com/explore) 这个地址来了解 Gitee 上的优秀开源项目
4. [GVP](https://gitee.com/gvp) 全称是 Gitee 最有价值开源项目，是综合评定出的优秀开源项目
5. Gitee 官方提供的使用手册 [https://gitee.com/help](https://gitee.com/help)
6. Gitee 封面人物是一档用来展示 Gitee 会员风采的栏目 [https://gitee.com/gitee-stars/](https://gitee.com/gitee-stars/)