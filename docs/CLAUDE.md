# CLAUDE.md - 人员A专用

This file provides guidance for 人员A when working on the 《以太伙伴 Aethel》规划Agent模块。

## 项目需求文档
参见 `docs/《以太伙伴 Aethel》软件需求规格说明书 3745fa5e3c0480248e89deacff16bc37.md`

## 项目设计文档
参见 `docs/《以太伙伴 Aethel》软件设计文档 3725fa5e3c0480f4bb67d22f2a851efc.md`

## 项目文档位置

所有项目文档统一存放在 `docs/` 目录下：
- `docs/CLAUDE.md` - 本文件（项目指导文档）
- `docs/《以太伙伴 Aethel》软件需求规格说明书` - 需求文档
- `docs/《以太伙伴 Aethel》软件设计文档` - 设计文档
- `docs/人员A任务清单.md` - 详细任务清单
- `docs/人员A接口文档.md` - 接口规范文档
- `docs/技术栈与敏捷开发方案.md` - 技术栈方案

## 项目概述

**你的模块**: 规划Agent（前后端）
**核心任务**: 用户认证、AI对话、规划生成、记忆系统
**预计工作量**: 22.5小时（独立）+ 8小时（协作）

## 你的技术栈

### 后端
- Java 17 + Spring Boot 3.2+
- MyBatis Plus
- Spring Security + JWT
- OkHttp（调用DeepSeek API）

### 前端
- Next.js 14 + TypeScript
- shadcn/ui
- Zustand状态管理

## 你的文件结构

### 后端（你负责的文件）
```
backend/src/main/java/com/aethel/
├── controller/
│   ├── AuthController.java        # 你负责
│   ├── AgentController.java       # 你负责
│   └── PlanningController.java    # 你负责
├── service/
│   ├── AuthService.java           # 你负责
│   ├── AgentService.java          # 你负责
│   ├── PlanningService.java       # 你负责
│   ├── LLMService.java            # 你负责
│   └── MemoryService.java         # 你负责
├── mapper/
│   ├── UserMapper.java            # 你负责
│   └── PlanMapper.java            # 你负责
├── entity/
│   ├── User.java                  # 你负责
│   └── Plan.java                  # 你负责
├── dto/request/
│   ├── RegisterRequest.java       # 你负责
│   ├── LoginRequest.java          # 你负责
│   ├── ChatRequest.java           # 你负责
│   └── GeneratePlanRequest.java   # 你负责
├── dto/response/
│   └── ApiResponse.java           # 你负责（共享）
├── config/
│   ├── SecurityConfig.java        # 你负责
│   └── JwtConfig.java             # 你负责
└── util/
    └── JwtUtil.java               # 你负责
```

### 前端（你负责的文件）
```
frontend/
├── app/
│   ├── auth/login/page.tsx        # 你负责
│   ├── agent/                     # 你负责
│   │   ├── chat/page.tsx
│   │   ├── plan/page.tsx
│   │   └── plan/initial/page.tsx
│   └── agent/plan/adjust/page.tsx # 你负责（P1）
├── components/
│   └── agent/                     # 你负责
│       └── ChatMessage.tsx        # 你负责
└── lib/
    ├── api.ts                     # 共同维护
    ├── store.ts                   # 你负责UserStore部分
    └── types.ts                   # 共同维护
```

## 你的API接口

### 认证模块
- `POST /api/auth/register` - 用户注册
- `POST /api/auth/login` - 用户登录

### 规划Agent模块
- `POST /api/agent/chat` - AI对话
- `POST /api/agent/generate-plan` - 生成规划
- `GET /api/plans/current` - 获取当前规划
- `POST /api/plans/adjust` - 请求调整（P1）
- `POST /api/plans/adjust/accept` - 采纳调整（P1）

### 记忆模块（P1）
- `GET /api/memory/recent` - 获取最近对话

详细接口规范见 `docs/人员A接口文档.md`

## 你的任务清单（按Sprint）

### Sprint 1 (Day 1-2): 基础搭建 + 用户模块 (7h)
- [ ] 后端项目初始化、依赖配置
- [ ] User、Plan实体类
- [ ] AuthController、AuthService
- [ ] 注册/登录接口
- [ ] JWT工具类
- [ ] 前端登录页面
- [ ] Zustand UserStore

### Sprint 2 (Day 2-3): 规划Agent核心 (10.5h)
- [ ] LLMService（OkHttp调用DeepSeek）
- [ ] AgentController、chat接口
- [ ] generate-plan接口
- [ ] PlanningController、current接口
- [ ] 前端对话页面
- [ ] 前端规划输入页面
- [ ] 前端规划展示页面

### Sprint 3 (Day 3-4): 记忆与调整 (5h, P1)
- [ ] memory接口
- [ ] adjust接口
- [ ] adjust/accept接口
- [ ] 前端规划调整页面

详细任务见 `docs/人员A任务清单.md`

## 常用命令

```bash
# 启动后端
cd backend
mvn spring-boot:run

# 访问API文档
http://localhost:8080/swagger-ui.html

# 前端开发
cd frontend
npm run dev
```

## 与人员B的协作点

1. **JWT认证**: 你实现认证，人员B需要使用你的token
2. **users表**: 共享，由你维护
3. **API联调**: 每日14:00-16:00 vibe coding时间
4. **共同维护文件**:
   - `frontend/lib/api.ts` - API调用封装
   - `frontend/lib/types.ts` - 类型定义

## 你的环境变量配置

在 `backend/src/main/resources/application.yml` 中:
```yaml
deepseek:
  api:
    key: ${DEEPSEEK_API_KEY}
    url: https://api.deepseek.com/v1/chat/completions

jwt:
  secret: ${JWT_SECRET:aethel-secret-key}
  expiration: 604800000
```

## 重点关注

1. **DeepSeek API调用**: 使用OkHttp，处理超时和错误
2. **JWT生成和验证**: 使用jjwt库
3. **规划JSON解析**: 大模型返回的JSON需要正确解析
4. **前端API调用**: 统一通过api.ts调用，携带token

## Sprint时间表

| 时间 | 你的任务 |
|------|----------|
| Day 1 上午 | 项目初始化、数据库Schema |
| Day 1 下午 | Auth接口、登录页面 |
| Day 2 上午 | LLM集成、chat接口 |
| Day 2 下午 | 对话页面、联调 |
| Day 3 上午 | generate-plan接口 |
| Day 3 下午 | 规划页面、联调 |
| Day 4 | P1功能（如有时间） |
| Day 5 | Bug修复、联调 |
| Day 6-7 | 展示准备 |