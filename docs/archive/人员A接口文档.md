# 人员A接口文档 - 规划Agent模块

**负责人**：人员A
**负责模块**：规划Agent、记忆系统、仪表盘、报告、日历阶段
**已由人员B完成**：用户认证（AuthController / AuthService / JWT / SecurityConfig）

---

## 通用约定

### Base URL
```
开发环境: http://localhost:8080/api
生产环境: https://your-app.railway.app/api
```

### 请求头
```
Content-Type: application/json
Authorization: Bearer {token}  // 需要登录的接口
```

### 日期格式
- 所有日期统一使用 **ISO 8601** 格式：`YYYY-MM-DD`（如 `2026-06-04`）
- 时间戳使用 **ISO 8601** 格式：`2026-06-04T10:00:00Z`
- 日历模块中的 `start_date` / `end_date` 同样使用 `YYYY-MM-DD`

### 通用响应格式

**成功响应**：
```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

**失败响应**：
```json
{
  "code": 400,
  "message": "错误描述",
  "data": null
}
```

### 错误码
| code | 说明 |
|------|------|
| 200 | 成功 |
| 400 | 请求参数错误 |
| 401 | 未登录或Token过期 |
| 404 | 资源不存在 |
| 500 | 服务器内部错误 |

---

## 1. 用户认证模块（🤝 人员B已实现）

> 此模块由人员B在 `origin/devLsj` 分支上完成。合并到 develop 后可直接使用。
> 
> **实现内容**：AuthController / AuthService / UserMapper / JwtUtil / SecurityConfig / CorsConfig

### 1.1 POST /api/auth/register - 用户注册  ✅

**描述**：注册新用户（人员B已实现）

**请求头**：
```
Content-Type: application/json
```

**请求体**：
```json
{
  "username": "string",  // 必填，3-20字符
  "password": "string",  // 必填，6-20字符
  "email": "string"      // 选填，邮箱地址
}
```

**成功响应**：
```json
{
  "code": 200,
  "message": "注册成功",
  "data": {
    "user_id": "550e8400-e29b-41d4-a716-446655440000",
    "username": "student001"
  }
}
```

**错误响应**：
```json
{ "code": 400, "message": "用户名已存在", "data": null }
{ "code": 400, "message": "用户名长度必须在3-20字符之间", "data": null }
```

---

### 1.2 POST /api/auth/login - 用户登录  ✅

**描述**：用户登录并获取JWT Token（人员B已实现）

**请求体**：
```json
{
  "username": "string",  // 必填
  "password": "string"   // 必填
}
```

**成功响应**：
```json
{
  "code": 200,
  "message": "登录成功",
  "data": {
    "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
    "user": {
      "user_id": "550e8400-e29b-41d4-a716-446655440000",
      "username": "student001"
    }
  }
}
```

**错误响应**：
```json
{ "code": 401, "message": "用户名或密码错误", "data": null }
```

**Token说明**：登录后前端存localStorage，后续接口通过 `Authorization: Bearer {token}` 携带，有效期7天。

> ✅ **前端对接状态**：人员B已创建 `api.ts` 统一管理Token（自动携带、401拦截），`store.ts` 已包含 UserStore 管理登录状态。前端 `/auth/login` 页面仍需创建。

---

## 2. 规划Agent模块

### 2.1 POST /api/agent/chat - AI对话  ✅
_状态：已实现，Agent C 完成_

**描述**：与AI规划助手进行对话

**请求体**：
```json
{
  "message": "string"  // 用户消息
}
```

**成功响应**：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "reply": "好的，我了解了。你的目标是考研英语达到80分...",
    "is_suggestion": false,
    "suggestion_id": null
  }
}
```

**字段说明**：
- `reply`: AI回复内容
- `is_suggestion`: 是否为调整建议
- `suggestion_id`: 建议ID（如有）

**错误响应**：
```json
{ "code": 401, "message": "未登录", "data": null }
{ "code": 500, "message": "AI服务暂时不可用", "data": null }
```

---

### 2.2 POST /api/agent/generate-plan - 生成规划

**描述**：根据用户输入生成长期规划。前端冷启动引导（苏格拉底提问 / 一句话快速输入）最终都调用此接口。

**请求体**：
```json
{
  "goal": "string",           // 必填，目标描述
  "duration_weeks": 12,       // 必填，预计周期（周）
  "daily_hours": 3,           // 必填，每天可用时间（小时）
  "current_level": "string"   // 选填，当前水平描述
}
```

**成功响应**：
```json
{
  "code": 200,
  "message": "规划生成成功",
  "data": {
    "plan_id": "660e8400-e29b-41d4-a716-446655440001",
    "goal": "考研英语，目标80分",
    "status": "active",
    "phases": [
      {
        "phase_id": "670e8400-e29b-41d4-a716-446655440002",
        "name": "第一阶段：基础夯实（第1-4周）",
        "week_start": 1,
        "week_end": 4,
        "description": "重点掌握核心词汇和基础语法，打牢基础",
        "tasks": [
          {
            "task_id": "680e8400-e29b-41d4-a716-446655440003",
            "title": "每日背诵50个核心词汇",
            "type": "daily",
            "priority": "P0",
            "estimated_minutes": 30
          }
        ]
      }
    ],
    "created_at": "2026-06-03T10:00:00Z"
  }
}
```

**字段说明**：
- `plan_id`: 规划唯一标识
- `status`: 规划状态（active / paused / completed）
- `phases[].tasks[].priority`: P0=当日必须完成 / P1=建议完成 / P2=有余力再做
- `phases[].tasks[].type`: daily（每日重复）/ weekly（周任务）/ milestone（里程碑节点）
- `phases[].tasks[].estimated_minutes`: 预估耗时（分钟），前端番茄钟关联任务时使用

> 🔔 **前后端字段映射说明**：
> - 后端 API 统一使用 **snake_case**（如 `plan_id`、`estimated_minutes`）
> - 前端 TypeScript 类型使用 **camelCase**（如 `planId`、`estimatedMinutes`）
> - 前端会在 api.ts 中做自动转换，后端无需关注

---

### 2.3 GET /api/plans/current - 获取当前规划

**描述**：获取用户的当前活跃规划。前端规划看板页打开时调用。

**成功响应**：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "plan_id": "660e8400-e29b-41d4-a716-446655440001",
    "goal": "考研英语，目标80分",
    "status": "active",
    "phases": [...],
    "current_phase": {
      "phase_id": "670e8400-e29b-41d4-a716-446655440002",
      "name": "第一阶段：基础夯实（第1-4周）",
      "progress": 0.25,
      "week_start": 1,
      "week_end": 4
    },
    "version_history": [
      { "version": "v1.0", "updated_at": "2026-06-03T10:00:00Z", "description": "初始版本" },
      { "version": "v1.1", "updated_at": "2026-06-04T14:00:00Z", "description": "已调整（缩减词汇量）" }
    ],
    "created_at": "2026-06-03T10:00:00Z",
    "updated_at": "2026-06-04T14:00:00Z"
  }
}
```

**新增字段**：
- `version_history`: 历史版本列表，前端"历史版本"切换使用

> ⚠️ **前端实现状态**：规划看板页的 phases 在前端组件中对应名为 `stages`，联调时需注意 API 返回字段为 `phases`，前端会在 api 层做字段映射。

**错误响应**：
```json
{ "code": 404, "message": "暂无规划", "data": null }
```

---

### 2.4 POST /api/plans/adjust - 请求调整规划

**描述**：用户请求调整当前规划，AI生成调整建议。前端点击"调整规划"→ 填写原因 → 调用此接口。

**请求体**：
```json
{
  "plan_id": "string",     // 必填，规划ID
  "reason": "string"       // 必填，调整原因
}
```

**成功响应**：
```json
{
  "code": 200,
  "message": "调整建议已生成",
  "data": {
    "adjustment_id": "6b0e8400-e29b-41d4-a716-446655440008",
    "plan_id": "660e8400-e29b-41d4-a716-446655440001",
    "suggested_changes": [
      {
        "type": "reduce_task",
        "phase_id": "670e8400-e29b-41d4-a716-446655440002",
        "task_id": "680e8400-e29b-41d4-a716-446655440003",
        "description": "每日背诵词汇从50个减到30个，预计时间从30分钟减到20分钟",
        "new_value": {
          "title": "每日背诵30个核心词汇",
          "estimated_minutes": 20
        }
      },
      {
        "type": "extend_phase",
        "phase_id": "670e8400-e29b-41d4-a716-446655440002",
        "description": "第一阶段延长2周（从第4周延长至第6周）",
        "new_value": {
          "week_end": 6,
          "name": "第一阶段：基础夯实（第1-6周）"
        }
      }
    ],
    "reasoning": "根据你的情况，建议减少每日词汇量并延长第一阶段周期...",
    "intention": {
      "tag": "时间压力",
      "question": "看起来你近期学业压力增大，所以主动缩减了每日任务量，对吗？",
      "details": "基于你将每日词汇从50减到30，且延长了第一阶段周期，推测你的主要意图是减轻每日负荷"
    },
    "created_at": "2026-06-03T10:00:00Z"
  }
}
```

**新增响应字段**：
- `intention`: AI对用户调整意图的推测
  - `tag`: 意图标签（时间压力 / 进度超前 / 目标调整 / 其他）
  - `question`: 向用户确认的提问
  - `details`: 推测依据

---

### 2.5 POST /api/plans/adjust/accept - 采纳调整建议

**描述**：用户采纳AI的调整建议，应用变更。前端点击"采纳建议"时调用。

**请求体**：
```json
{
  "adjustment_id": "string"  // 必填，调整建议ID
}
```

**成功响应**：
```json
{
  "code": 200,
  "message": "调整已应用",
  "data": {
    "plan_id": "660e8400-e29b-41d4-a716-446655440001",
    "updated_phases": [...],
    "updated_at": "2026-06-03T10:00:00Z",
    "version": "v1.1",
    "change_log": [
      {
        "time": "2026-06-03T10:00:00Z",
        "changes": ["任务680e8400：词汇量从50减到30", "阶段670e8400：延长至第6周"]
      }
    ]
  }
}
```

---

### 2.6 POST /api/plans/adjust/intention - 反馈调整意图

**描述**：用户对AI推测的调整意图进行确认或修正。前端意图推测确认卡片中点击"是的，没错"或"不太准确"时调用。

**请求体**：
```json
{
  "adjustment_id": "string",  // 必填，调整建议ID
  "intention_tag": "string",  // 必填，意图标签
  "confirmed": true,          // 必填，true=确认，false=修正
  "correction": "string"      // 选填，如果修正，用户给出的正确意图
}
```

**成功响应**：
```json
{
  "code": 200,
  "message": "意图已记录",
  "data": {
    "adjustment_id": "6b0e8400-e29b-41d4-a716-446655440008",
    "intention_tag": "时间压力",
    "confirmed": true,
    "recorded": true
  }
}
```

---

### 2.7 POST /api/plans/adjust/reject - 忽略调整建议

**描述**：用户忽略调整建议。前端点击"忽略"时调用。

**请求体**：
```json
{
  "adjustment_id": "string"  // 必填，调整建议ID
}
```

**成功响应**：
```json
{
  "code": 200,
  "message": "已忽略",
  "data": null
}
```

---

## 3. 仪表盘模块（新增）

### 3.1 GET /api/dashboard/metrics - 获取仪表盘数据

**描述**：获取首页仪表盘需要的核心指标数据。前端首页打开时调用。

**请求示例**：
```bash
curl -X GET http://localhost:8080/api/dashboard/metrics \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
```

**成功响应**：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "today_tasks": {
      "total": 12,
      "completed": 10
    },
    "completion_rate": 0.85,
    "focus_minutes": 156,
    "streak_days": 7,
    "weekly_trend": [
      { "date": "2026-05-29", "rate": 0.60 },
      { "date": "2026-05-30", "rate": 0.75 },
      { "date": "2026-05-31", "rate": 0.80 },
      { "date": "2026-06-01", "rate": 0.70 },
      { "date": "2026-06-02", "rate": 0.85 },
      { "date": "2026-06-03", "rate": 0.90 },
      { "date": "2026-06-04", "rate": 0.83 }
    ],
    "phase_progress": {
      "name": "第一阶段：基础巩固",
      "progress": 0.50,
      "start": "2026-06-03",
      "end": "2026-07-15"
    },
    "recent_adjustments": [
      {
        "adjustment_id": "6b0e8400-...",
        "reason": "最近学校有考试，每天只能投入2小时",
        "intention_tag": "时间压力",
        "status": "accepted",
        "created_at": "2026-06-04"
      }
    ]
  }
}
```

**字段说明**：
- `today_tasks`: 今日任务完成情况（数据来自Todo模块，规划侧需汇总）
- `completion_rate`: 今日完成率（0-1）
- `focus_minutes`: 今日专注时长（分钟，数据来自番茄钟模块）
- `streak_days`: 连续打卡天数
- `weekly_trend`: 近7天完成率趋势
- `phase_progress`: 当前阶段进度
- `recent_adjustments`: 最近3条调整记录

---

## 4. 报告模块（新增）

### 4.1 GET /api/reports/daily - 获取日报

**描述**：获取每日报告数据，含AI洞察和建议。前端报告页打开时调用。

**查询参数**：
| 参数 | 类型 | 必填 | 默认值 | 说明 |
|------|------|------|--------|------|
| date | string | 否 | 今天 | 日期（YYYY-MM-DD） |

**成功响应**：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "date": "2026-06-04",
    "stats": {
      "completion_rate": 0.83,
      "focus_minutes": 156,
      "streak_days": 7,
      "adoption_rate": 0.72
    },
    "ai_insights": {
      "strengths": [
        { "title": "趋势向好", "description": "任务完成率连续3天提升，专注时长保持稳定" }
      ],
      "risks": [
        { "title": "需要注意", "description": "统计心理学专项训练进度落后于规划" }
      ]
    },
    "adjustment_patterns": [
      {
        "tag": "时间压力",
        "count": 2,
        "trend": "up",
        "description": "因外部事务主动缩减任务量"
      },
      {
        "tag": "进度超前",
        "count": 1,
        "trend": "stable",
        "description": "提前完成阶段目标，申请加速"
      }
    ],
    "suggestions": [
      "将统计心理学训练拆分为2个25分钟番茄钟，降低单次压力",
      "明日上午优先完成P0任务，下午处理P1任务",
      "建议明日增加15分钟长难句专项训练"
    ]
  }
}
```

### 4.2 GET /api/reports/adjustment-patterns - 调整模式分析

**描述**：获取用户近期的调整模式汇总，用于报告中展示。

**查询参数**：
| 参数 | 类型 | 必填 | 默认值 | 说明 |
|------|------|------|--------|------|
| days | integer | 否 | 7 | 统计天数范围 |

**成功响应**：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "total_adjustments": 3,
    "patterns": [
      { "tag": "时间压力", "count": 2, "trend": "up", "description": "因外部事务主动缩减任务量" },
      { "tag": "进度超前", "count": 1, "trend": "stable", "description": "提前完成阶段目标" }
    ],
    "ai_summary": "本周你共调整了3次规划，其中有2次是缩减任务量，是否考虑重新评估每日总负荷？"
  }
}
```

---

## 5. 日历阶段模块（新增）

### 5.1 GET /api/calendar/phases - 获取日历阶段数据

**描述**：获取规划阶段的时间范围，用于日历页的阶段覆盖层展示。

**成功响应**：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "phases": [
      {
        "phase_id": "670e8400-...",
        "name": "第一阶段：基础巩固",
        "start_date": "2026-06-03",
        "end_date": "2026-07-15",
        "progress": 0.50,
        "task_completion": {
          "total": 10,
          "completed": 5
        }
      },
      {
        "phase_id": "670e8400-...",
        "name": "第二阶段：强化提升",
        "start_date": "2026-07-16",
        "end_date": "2026-08-31",
        "progress": 0,
        "task_completion": { "total": 8, "completed": 0 }
      }
    ],
    "milestones": [
      { "date": "2026-06-10", "title": "第一阶段节点", "description": "准备第一阶段总结报告" }
    ],
    "daily_tasks": [
      { "date": "2026-06-03", "completed": 2, "total": 2 },
      { "date": "2026-06-04", "completed": 1, "total": 3 }
    ]
  }
}
```

**字段说明**：
- `phases`: 各阶段的时间范围和进度
- `milestones`: 关键节点列表
- `daily_tasks`: 每日任务完成情况（用于日历格子上标记✓）

---

## 6. 记忆系统模块

### 6.1 GET /api/memory/recent - 获取最近对话  ✅

_状态：已实现，人员A完成。AgentController.chat 自动持久化消息到 chat_messages 表。_

**描述**：获取用户最近的对话历史，用于上下文记忆。

**查询参数**：
| 参数 | 类型 | 必填 | 默认值 | 说明 |
|------|------|------|--------|------|
| limit | integer | 否 | 10 | 返回的对话数量 |

**成功响应**：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "conversations": [
      {
        "conversation_id": "6c0e8400-...",
        "created_at": "2026-06-03T09:30:00Z",
        "messages": [
          { "role": "user", "content": "我考研英语，目标80分" },
          { "role": "assistant", "content": "好的，我了解了..." }
        ]
      }
    ],
    "total": 2
  }
}
```

> ✅ **前端实现状态**：记忆系统已在前端集成。Chat 页面调用 `memoryApi.getRecentConversations()` 加载历史记录。

---

## 7. 接口总览（前端→后端映射）

| 前端页面 | 调用的接口 | 说明 |
|----------|-----------|------|
| `/` 首页 | `GET /api/dashboard/metrics` | 仪表盘数据 |
| `/planning` 规划页 | `GET /api/plans/current` | 加载规划 |
| | `POST /api/agent/generate-plan` | 冷启动生成规划 |
| | `POST /api/plans/adjust` | 请求调整 |
| | `POST /api/plans/adjust/accept` | 采纳调整 |
| | `POST /api/plans/adjust/intention` | 意图确认反馈 |
| | `POST /api/plans/adjust/reject` | 忽略调整 |
| `/chat` 对话页 | `POST /api/agent/chat` | AI对话 |
| `/reports` 报告页 | `GET /api/reports/daily` | 日报数据 |
| | `GET /api/reports/adjustment-patterns` | 调整模式分析 |
| `/calendar` 日历 | `GET /api/calendar/phases` | 阶段覆盖数据 |
| `/todos` 待办 | — | 走人员B的Todo接口 |
| `/timer` 番茄钟 | `GET /api/plans/current` | 加载规划任务列表用于关联 |
| | `POST /api/timer/sessions` | 记录番茄钟会话（人员B接口） |
| `/agents` 定制Agent | `GET /api/agents` | 获取Agent列表（见第9节） |
| | `POST /api/agents` | 创建Agent |
| | `PATCH /api/agents/:id/link` | 设置关联状态 |
| `/settings` 设置 | — | 纯前端配置，无后端接口 |

---

## 8. 联调注意事项

1. **跨域问题**：后端已配置 CORS（`@CrossOrigin(origins = "*")`）
2. **Token管理**：前端已通过 `src/lib/api.ts` 统一携带 token（自动从 localStorage 读取 + 401 跳转登录）
3. **慢接口处理**：大模型相关接口可能较慢，前端已展示加载状态（chat/planning 均有 spinner）
4. **请求重试**：大模型接口失败时可考虑重试1次

### 8.1 当前对接状态

| 模块 | 实现状态 | 说明 |
|------|---------|------|
| 页面UI | ✅ 全部完成 | 10个页面均有完整UI |
| API调用 | ✅ 已完成 | `src/lib/api.ts` 统一封装（含 Token 管理 + snakeToCamel） |
| Token管理 | ✅ 已完成 | api.ts 统一携带 + 401 跳转 + store.ts 持久化 |
| Auth登录/注册 | ✅ 已完成 | 前端 login/register 页面 + AuthStore + 路由守卫 |
| timer/todos对接 | ✅ 已完成 | 人员B已对接真实API |
| chat 对话 | ✅ 已完成 | 后端 AgentController + 前端 chat 页面对接真实 API + 记忆系统 |
| planning 规划 | ✅ 已完成 | generate/current/adjust 全闭环 + 前端对接 |
| dashboard 仪表盘 | ✅ 已完成 | 首页对接真实 GET /api/dashboard/metrics |
| reports 报告 | ✅ 已完成 | 报告页对接真实 GET /api/reports/daily |
| calendar 日历 | ✅ 已完成 | 日历页对接真实 GET /api/calendar/phases |
| agents 定制 Agent | ✅ 已完成 | 后端 CRUD + 前端对接 |
| memory 记忆系统 | ✅ 已完成 | GET /api/memory/recent + AgentController 自动持久化 |

---

## 9. 定制 Agent 模块（新增）

### 9.1 GET /api/agents - 获取Agent列表

**描述**：获取用户创建的所有自定义Agent。前端 `/agents` 页面打开时调用。

**成功响应**：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "agents": [
      {
        "agent_id": "6d0e8400-e29b-41d4-a716-446655440009",
        "name": "英语阅读教练",
        "role": "知识教练型",
        "type": "planning",
        "linked_to_main_goal": true,
        "status": "active",
        "created_at": "2026-06-03T10:00:00Z"
      }
    ]
  }
}
```

### 9.2 POST /api/agents - 创建Agent

**描述**：用户基于模板创建新的自定义Agent。

**请求体**：
```json
{
  "name": "string",        // 必填，Agent名称
  "role": "string",        // 必填，角色类型（知识教练型/心理陪伴型/效率监督型）
  "linked_to_main_goal": true   // 是否关联主规划
}
```

**成功响应**：
```json
{
  "code": 200,
  "message": "创建成功",
  "data": {
    "agent_id": "6d0e8400-e29b-41d4-a716-446655440009",
    "name": "英语阅读教练",
    "role": "知识教练型",
    "linked_to_main_goal": true,
    "status": "active",
    "created_at": "2026-06-03T10:00:00Z"
  }
}
```

### 9.3 PATCH /api/agents/:agent_id/link - 设置关联状态

**描述**：切换Agent与主规划的关联状态。

**请求体**：
```json
{
  "linked_to_main_goal": false
}
```

**成功响应**：
```json
{
  "code": 200,
  "message": "关联状态已更新",
  "data": {
    "agent_id": "6d0e8400-...",
    "linked_to_main_goal": false
  }
}
```

---

## 10. 与人员B的接口协作

### 10.1 数据共享
- `users`表：人员A维护
- `plans`表：人员A维护
- `agents`表：人员A维护
- 仪表盘中的 `focus_minutes` 和 `today_tasks` 需从人员B的模块汇总

### 10.2 联调排期
- Day 2下午：对话 + 规划生成联调
- Day 3下午：规划调整 + 仪表盘联调
- Day 4下午：完整流程 + 报告联调
- Day 5上午：定制Agent + 番茄钟关联联调