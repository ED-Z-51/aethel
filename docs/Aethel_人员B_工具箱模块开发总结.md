# 《以太伙伴 Aethel》 人员B 工具箱模块开发总结

> 生成日期：2026-06-04 | 分支：devLsj | 开发模式：Vibe Coding + 敏捷开发

---

## 一、技术栈

| 层级 | 技术 | 版本 | 用途 |
|------|------|------|------|
| 后端语言 | Java | 17+ | LTS 版本 |
| 后端框架 | Spring Boot | 3.2.5 | Web 框架 |
| ORM | MyBatis Plus | 3.5.5 | 数据访问 |
| 认证 | Spring Security + JWT | 6.2+ / 0.12.5 | 登录鉴权 |
| 数据库 | PostgreSQL | 15+ | 关系型数据库 |
| 大模型 | OkHttp → DeepSeek | 4.12.0 | AI 调用 |
| 前端框架 | Next.js | 14 (App Router) | SSR |
| 前端语言 | TypeScript | 5+ | 类型安全 |
| UI | shadcn/ui + Tailwind | — | 组件库 |
| 状态管理 | Zustand | 4.5.2 | 状态管理 |

---

## 二、人员B 负责模块

| 模块 | 后端接口数 | 前端页面 |
|------|-----------|---------|
| 番茄钟 | 6 个 | /timer |
| 统计数据 | 1 个 | / (首页看板) |
| Todo 待办 | 5 个 | /todos |
| 认证（与人员A共用） | 2 个 | — |

---

## 三、数据库表结构（人员B 负责）

### timers（番茄钟运行表）
`timer_id(PK), user_id(FK), task_name, task_id, tag, duration_minutes, start_time, end_time, status(running/paused/completed), elapsed_seconds, created_at`

### pomodoro_records（番茄钟完成记录表）
`record_id(PK), user_id(FK), timer_id, task_name, task_id, tag, duration_seconds, status(completed/interrupted), completed_at`

### todos（待办表）
`todo_id(PK), user_id(FK), title, priority(P0/P1/P2), stage, source(planning/manual), plan_task_id, status(pending/completed), due_date, created_at, completed_at`

---

## 四、接口详情

### 4.1 番茄钟 API

| 方法 | 路径 | 功能 | 返回字段 |
|------|------|------|---------|
| POST | /api/timer/start | 开始番茄钟 | timer_id, status, remaining_seconds |
| POST | /api/timer/pause | 暂停 | timer_id, status(paused), elapsed_seconds |
| POST | /api/timer/resume | 恢复 | timer_id, status(running), remaining_seconds |
| POST | /api/timer/complete | 完成（自动写记录） | timer_id, status(completed), actual_duration_seconds |
| GET | /api/timer/current | 当前状态（每秒轮询） | timer_id, status, remaining_seconds |
| GET | /api/timer/today | 今日记录+汇总 | sessions[] + summary{completed_count, total_minutes, streak_count} |

### 4.2 统计 API

| 方法 | 路径 | 功能 | 返回字段 |
|------|------|------|---------|
| GET | /api/stats/summary?period=week/month/all | 统计摘要 | total_pomodoros, total_minutes, daily_pomodoros[], tags_distribution, average_duration, longest_streak |

### 4.3 Todo API

| 方法 | 路径 | 功能 | 返回字段 |
|------|------|------|---------|
| POST | /api/todos | 创建待办 | todo_id, title, priority, stage, source, status |
| GET | /api/todos?status=&source=&date= | 列表筛选 | todos[] + summary{total, completed, from_planning, from_manual} |
| PATCH | /api/todos/{id}/complete | 标记完成 | todo_id, status(completed) |
| DELETE | /api/todos/{id} | 删除 | — |
| GET | /api/todos/daily-summary | 每日汇总 | daily[{date, total, completed}] |

---

## 五、Mapper 新增方法

| 文件 | 方法 | 功能 |
|------|------|------|
| TimerMapper | findActiveByUserId(userId) | 查询用户活跃番茄钟 |
| TimerMapper | expireOvertimeTimers(userId) | 清理超时 running 状态 |
| PomodoroRecordMapper | getDailyStats(userId, start, end) | 按日期分组统计 |
| PomodoroRecordMapper | getLongestStreak(userId) | 窗口函数计算最长连续打卡 |
| PomodoroRecordMapper | getTagDistribution(userId, start, end) | 标签统计分布 |
| TodoMapper | findByFilters(userId, status, source, date) | 动态 SQL 多条件筛选 |
| TodoMapper | getDailySummary(userId, start, end) | 每日任务完成汇总 |

---

## 六、前端对接详情

| 页面 | 原状态 | 现状态 | 对接内容 |
|------|--------|--------|---------|
| /timer | 全 Mock（3条假记录） | 调真实 API | start/pause/resume/complete + 每秒轮询 + 今日记录 |
| /todos | 全 Mock（6条假数据） | 调真实 API | 列表加载、勾选完成、删除、新增弹窗（P0/P1/P2） |
| / (首页) | 全 Mock | 部分真实 | focusMinutes/streakDays 来自 timer+stats API |
| lib/api.ts | 不存在 | 新建 | auth/timer/stats/todo 四套接口封装 |

---

## 七、文件总览

### 后端 30 个文件

| 目录/文件 | 说明 |
|-----------|------|
| pom.xml | Maven 依赖（Spring Boot / MyBatis / JWT / PostgreSQL） |
| AethelApplication.java | Spring Boot 主入口 |
| config/ (4个) | Security / CORS / JWT Filter / MyBatis Plus 配置 |
| util/JwtUtil.java | JWT 生成/解析/验证工具 |
| entity/ (4个) | User / Timer / PomodoroRecord / Todo |
| mapper/ (4个) | 各实体 Mapper + 统计查询 |
| dto/ (4个) | LoginRequest / RegisterRequest / StartTimerRequest / ApiResponse |
| service/ (4个) | AuthService / TimerService / StatsService / TodoService |
| controller/ (4个) | AuthController / TimerController / StatsController / TodoController |
| application.yml | 应用配置 |
| db/schema.sql | 9 张表建表脚本 |

### 前端修改

| 文件 | 操作 |
|------|------|
| lib/api.ts | **新建** — 统一 API 调用层 |
| lib/store.ts | **修改** — 新增 useAuthStore |
| app/page.tsx | **修改** — 从 mock 改为调 stats+timer API |
| app/timer/page.tsx | **重写** — 从 mock 改为调真实 API |
| app/todos/page.tsx | **重写** — 从 mock 改为调真实 API |
| next.config.js | **修改** — 添加 API 代理 |

---

## 八、Git 提交记录（共 22 个，按时间序）

| 提交 ID | 提交信息 | 说明 |
|---------|---------|------|
| cd4c8db | 创建 pom.xml | Maven 依赖配置 |
| 5040838 | 创建 AethelApplication.java | 主入口 |
| c8d4e15 | 创建 config/ | 4 个配置类 |
| e411ace | 创建 JwtUtil.java | JWT 工具 |
| 29c911f | 创建 User.java | 用户实体 |
| 0b03630 | 创建 dto/ | 3 个 DTO |
| 3b5cf2a | 创建 UserMapper.java | 用户 Mapper |
| a14cf1f | 创建 AuthService.java | 认证服务 |
| 1e93852 | 创建 AuthController.java | 认证接口 |
| 85d5d5f | 创建 application.yml | 应用配置 |
| 1ff3e7b | 创建 schema.sql | 8 张表 |
| d1397e4 | 创建 Maven Wrapper | 构建支持 |
| 3bd0046 | 创建 Timer.java | 番茄钟实体 |
| c874f95 | 创建 PomodoroRecord.java | 记录实体 |
| 6f4a7b7 | 创建 TimerMapper.java | 番茄钟 Mapper |
| 16731b7 | 创建 PomodoroRecordMapper.java | 记录 Mapper |
| c089b34 | 创建 StartTimerRequest.java | 请求 DTO |
| b235f32 | 创建 TimerService.java | 番茄钟服务 |
| 414b98f | 创建 TimerController.java | 番茄钟接口 |
| 0a943ad | 前端接入番茄钟 API | api.ts + 页面重写 |
| cd3d7ec | 统计数据 + 看板 | Stats + 首页对接 |
| 4527750 | Todo 后端 + 前端对接 | CRUD + 页面重写 |

---

## 九、联调注意事项

- **数据库**：`docker run -d --name postgres-aethel -e POSTGRES_PASSWORD=postgres -p 5432:5432 postgres:15`
- **建表**：`psql -h localhost -U postgres -d postgres -f backend/src/main/resources/db/schema.sql`
- **后端启动**：`cd backend && .\mvnw spring-boot:run` → http://localhost:8080
- **前端启动**：`cd frontend && npm run dev` → http://localhost:3000
- **API 文档**：http://localhost:8080/swagger-ui.html
- **JWT**：先注册 → 登录获取 Token → 携带在 Authorization: Bearer 头
- **番茄钟轮询**：前端每 1 秒调 GET /api/timer/current
- **优先级枚举**：统一 P0(必须) / P1(建议) / P2(有余力)

### 前端 API 代理

前端通过 next.config.js 中的 `rewrites` 配置，将 `/api/*` 自动代理到 `http://localhost:8080/api/*`，解决跨域问题。前端代码中直接调用 `/api/timer/start` 等形式，无需写完整 URL。

---

> — 文档结束 —
