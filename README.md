# 以太伙伴 Aethel

《以太伙伴 Aethel》是一个以长期目标规划为核心的 AI 成长工作台。它把“对话制定规划、工具执行、数据反馈、记忆沉淀、Agent 协作”串成闭环，目标是做一个有记忆、会成长、可组队的学习伙伴。

## 当前状态

- 第一阶段基础功能：完成
- 第二阶段产品形态对齐：核心功能完成
- 前端迁移：Next.js 已迁移为 Vue 3 + Vite
- 当前主要方向：Vue 版收尾、文档同步、第三阶段体验增强

## 技术栈

### 后端

- Java 17
- Spring Boot 3.2.5
- MyBatis Plus 3.5.5
- Spring Security + JWT
- OkHttp 调用大模型 API
- MySQL 8.0（开发）

### 前端

- Vue 3
- Vite 5
- JavaScript ES Module
- Vue Router 4
- Pinia
- Tailwind CSS 3

## 项目结构

```text
aethel-repo/
├── backend/
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/aethel/
│       │   ├── AethelApplication.java
│       │   ├── config/
│       │   ├── controller/        # 13 个控制器
│       │   ├── dto/
│       │   ├── entity/
│       │   ├── mapper/
│       │   ├── service/           # 13 个服务
│       │   └── util/
│       └── resources/
│           ├── application.yml
│           └── db/
│               ├── schema.sql
│               └── migration.sql
├── frontend-vue/
│   ├── package.json
│   ├── vite.config.js
│   └── src/
│       ├── api/index.js
│       ├── router/index.js
│       ├── store/index.js
│       ├── components/
│       ├── utils/
│       └── views/                 # 14 个页面
├── docs/
│   ├── DEVELOPMENT_LOG.md
│   ├── VIBE_CODING_RULES.md
│   ├── 版本2.0优化方案.md
│   ├── 差距分析报告.md
│   ├── 端到端集成测试方案_v3_综合版.md
│   ├── 集成测试执行报告.md
│   └── archive/                   # 历史分工/旧接口/旧测试材料
├── CLAUDE.md
└── AGENTS.md
```

> `frontend/` 是旧前端迁移后的空壳目录，当前运行入口是 `frontend-vue/`。

## 核心功能

- 用户认证：注册、登录、JWT、路由守卫
- 规划 Agent：对话、冷启动、多轮引导、规划草案提取、确认保存
- 三段式规划：阶段目标、每日重复任务、里程碑
- 执行工具：Todo、日历、番茄钟
- 数据反馈：日报、周/月报告、零封监测、跨周期对比
- 分层记忆：`user_profiles`、System Prompt 注入、自笔记、信息包导出/导入
- 定制 Agent：创建、对话、关联主目标、能力报告、同步到规划 Agent
- 仪表盘：时间加权完成率、效率日历、精力分配、阶段甘特图
- 设置：用户自定义 API Key、API 地址、模型名

## 数据库

当前完整建库脚本位于：

- `backend/src/main/resources/db/schema.sql`

已有库增量升级脚本位于：

- `backend/src/main/resources/db/migration.sql`

当前核心表包括：

```text
users
user_profiles
user_api_keys
plans
plan_phases
plan_tasks
task_change_log
task_completions
todos
timers
pomodoro_records
chat_messages
agents
agent_reports
daily_reports
```

`adjustments` 表已经废弃并移除，手动变更审计统一走 `task_change_log`。

## 快速开始

### 启动后端

```bash
cd backend
mvn spring-boot:run
```

默认后端端口：`8080`

### 启动前端

```bash
cd frontend-vue
npm install
npm run dev
```

默认前端端口：`5173`

### 常用检查

```bash
cd backend && mvn compile
cd frontend-vue && npm run build
```

## 环境变量

```yaml
DEEPSEEK_API_KEY: 大模型 API Key
JWT_SECRET: JWT 签名密钥
SPRING_DATASOURCE_URL: 数据库连接
SPRING_DATASOURCE_USERNAME: 数据库用户名
SPRING_DATASOURCE_PASSWORD: 数据库密码
```

用户也可以在前端设置页配置自己的 API Key、API 地址和模型名。后端会优先使用用户配置，其次回退到环境变量。

## 文档入口

- `CLAUDE.md` / `AGENTS.md`：AI 助手启动总纲
- `docs/DEVELOPMENT_LOG.md`：跨 Session 开发日志
- `docs/版本2.0优化方案.md`：产品形态对齐方案与当前实现
- `docs/差距分析报告.md`：需求与实现差距
- `docs/端到端集成测试方案_v3_综合版.md`：当前测试方案
- `docs/答辩文档.md`：展示与答辩材料
