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
├── backend/                 # 后端服务
│   └── src/main/java/com/aethel/
│       ├── controller/     # 控制器层
│       ├── service/       # 业务逻辑层
│       ├── mapper/         # 数据访问层
│       ├── entity/         # 实体类
│       ├── dto/            # 数据传输对象
│       ├── config/        # 配置类
│       └── util/           # 工具类
├── frontend/               # 前端应用
│   ├── app/               # Next.js App Router
│   │   ├── auth/          # 认证相关页面
│   │   └── agent/         # Agent功能页面
│   ├── components/        # 可复用组件
│   └── lib/               # 工具库和配置
└── README.md              # 项目说明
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

## 开发计划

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

## 协作说明

1. **JWT认证**: 人员A实现认证，人员B需要使用token
2. **users表**: 共享表结构，由人员A维护
3. **API联调**: 每日14:00-16:00进行vibe coding
4. **共同维护文件**:
   - `frontend/lib/api.ts` - API调用封装
   - `frontend/lib/types.ts` - 类型定义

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