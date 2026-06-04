# 人员B接口文档 - 工具箱模块

**负责人**：人员B
**负责模块**：番茄钟、统计数据、Todo、日历任务状态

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

### 通用响应格式

**成功响应**：
```json
{ "code": 200, "message": "success", "data": {} }
```

**失败响应**：
```json
{ "code": 400, "message": "错误描述", "data": null }
```

### 错误码
| code | 说明 |
|------|------|
| 200 | 成功 |
| 400 | 请求参数错误 |
| 401 | 未登录或Token过期 |
| 404 | 资源不存在 |
| 409 | 状态冲突（如番茄钟正在运行） |
| 500 | 服务器内部错误 |

---

## 1. 番茄钟模块

### 1.1 POST /api/timer/start - 开始番茄钟

**描述**：开始一个新的番茄钟计时。前端"开始专注"时调用，需先选关联任务。

**请求体**：
```json
{
  "task_name": "string",       // 选填，任务名称
  "task_id": "string",         // 选填，关联的Todo ID
  "duration_minutes": 25,      // 选填，时长（分钟），默认25
  "tag": "string",             // 选填，标签
  "source": "planning"         // 选填，来源 planning/manual
}
```

**成功响应**：
```json
{
  "code": 200,
  "message": "番茄钟已启动",
  "data": {
    "timer_id": "6d0e8400-...",
    "task_name": "背诵英语单词",
    "task_id": "todo-001",
    "duration_minutes": 25,
    "tag": "英语",
    "status": "running",
    "start_time": "2026-06-03T10:00:00Z",
    "end_time": "2026-06-03T10:25:00Z",
    "elapsed_seconds": 0,
    "remaining_seconds": 1500
  }
}
```

---

### 1.2 POST /api/timer/pause - 暂停番茄钟

**请求体**：`{ "timer_id": "string" }`

**成功响应**：
```json
{ "code": 200, "data": { "timer_id": "...", "status": "paused", "elapsed_seconds": 120, "remaining_seconds": 1380 } }
```

---

### 1.3 POST /api/timer/resume - 恢复番茄钟

**请求体**：`{ "timer_id": "string" }`

**成功响应**：
```json
{ "code": 200, "data": { "timer_id": "...", "status": "running", "remaining_seconds": 1380 } }
```

---

### 1.4 POST /api/timer/complete - 完成番茄钟

**描述**：手动完成番茄钟，记录数据。前端点击"完成"时调用。

**请求体**：`{ "timer_id": "string" }`

**成功响应**：
```json
{
  "code": 200,
  "message": "番茄钟已完成",
  "data": {
    "timer_id": "6d0e8400-...",
    "status": "completed",
    "task_name": "背诵英语单词",
    "task_id": "todo-001",
    "tag": "英语",
    "actual_duration_seconds": 1500,
    "completed_at": "2026-06-03T10:25:00Z"
  }
}
```

**后端处理**：完成后自动写入 pomodoro_records 表，供统计和仪表盘使用。

---

### 1.5 GET /api/timer/current - 获取当前番茄钟状态

**描述**：获取用户当前正在运行或最近完成的番茄钟状态。前端每秒轮询。

**成功响应（运行中）**：
```json
{
  "code": 200, "data": {
    "timer_id": "6d0e8400-...",
    "task_name": "背诵英语单词",
    "status": "running",
    "elapsed_seconds": 120,
    "remaining_seconds": 1380
  }
}
```

**成功响应（无运行中）**：
```json
{ "code": 200, "data": { "timer_id": null, "status": null } }
```

---

### 1.6 GET /api/timer/today - 获取今日番茄钟记录

**描述**：获取用户今日的所有番茄钟完成记录。番茄钟页面"今日记录"列表使用。

**成功响应**：
```json
{
  "code": 200, "data": {
    "sessions": [
      {
        "record_id": "6e0e8400-...",
        "task_name": "心理学基础理论复习",
        "task_id": "todo-001",
        "duration_seconds": 1500,
        "status": "completed",
        "completed_at": "2026-06-04T09:30:00Z",
        "tag": "心理学"
      }
    ],
    "summary": {
      "completed_count": 1,
      "total_minutes": 25,
      "streak_count": 1
    }
  }
}
```

**前端使用**：首页仪表盘的 focus_minutes 和日历每日任务标记依赖此接口。

---

## 2. 统计数据模块

### 2.1 GET /api/stats/summary - 获取数据摘要

**描述**：获取用户的学习数据统计摘要，供首页仪表盘和报告页使用。

**查询参数**：
| 参数 | 类型 | 必填 | 默认值 | 说明 |
|------|------|------|--------|------|
| period | string | 否 | week | week=本周, month=本月, all=全部 |

**成功响应**：
```json
{
  "code": 200, "data": {
    "period": "week",
    "total_pomodoros": 15,
    "total_minutes": 375,
    "daily_pomodoros": [3, 2, 4, 3, 2, 1, 0],
    "daily_completion_rates": [0.8, 0.6, 0.9, 0.7, 0.5, 0.3, 0],
    "tags_distribution": { "英语": 5, "数学": 4, "专业课": 6 },
    "completion_rate": 0.87,
    "average_duration": 25,
    "longest_streak": 3
  }
}
```

**新增字段**：`daily_completion_rates` — 每日完成率数组（周一至周日），供仪表盘趋势图使用。

---

### 2.2 GET /api/stats/timeline - 获取时间线数据

**查询参数**：
| 参数 | 类型 | 必填 | 默认值 | 说明 |
|------|------|------|--------|------|
| start_date | string | 否 | 7天前 | YYYY-MM-DD |
| end_date | string | 否 | 今天 | YYYY-MM-DD |

**成功响应**：
```json
{
  "code": 200, "data": {
    "period": { "start_date": "2026-05-27", "end_date": "2026-06-03" },
    "records": [
      {
        "date": "2026-06-03",
        "pomodoros": [
          { "record_id": "...", "task_name": "背诵英语单词", "duration_minutes": 25, "completed_at": "..." }
        ],
        "total": 1, "total_minutes": 25
      }
    ],
    "total_records": 3
  }
}
```

---

## 3. Todo模块

### 3.1 POST /api/todos - 创建Todo

**描述**：创建一个新的Todo项。前端"新增任务"按钮或规划自动同步时调用。

**请求体**：
```json
{
  "title": "string",           // 必填
  "priority": "P0",            // 选填 P0/P1/P2，默认P1
  "stage": "string",           // 选填，所属阶段名称
  "source": "planning",        // 选填 planning/manual，默认manual
  "plan_task_id": "string",    // 选填，关联规划任务ID
  "due_date": "2026-06-05"     // 选填 YYYY-MM-DD
}
```

**成功响应**：
```json
{
  "code": 200, "data": {
    "todo_id": "6f0e8400-...",
    "title": "完成英语真题第3套",
    "priority": "P0",
    "stage": "第一阶段",
    "source": "planning",
    "status": "pending",
    "created_at": "2026-06-03T10:00:00Z"
  }
}
```

---

### 3.2 GET /api/todos - 获取Todo列表

**查询参数**：
| 参数 | 类型 | 必填 | 默认值 | 说明 |
|------|------|------|--------|------|
| status | string | 否 | all | all/pending/completed |
| source | string | 否 | all | all/planning/manual |
| date | string | 否 | — | 日期过滤 YYYY-MM-DD |

**成功响应**：
```json
{
  "code": 200, "data": {
    "todos": [
      {
        "todo_id": "6f0e8400-...",
        "title": "心理学基础理论复习",
        "priority": "P0",
        "stage": "第一阶段",
        "source": "planning",
        "status": "pending",
        "due_date": "2026-06-04",
        "created_at": "2026-06-03T10:00:00Z"
      },
      {
        "todo_id": "6f0e8400-...",
        "title": "整理错题本",
        "priority": "P2",
        "source": "manual",
        "status": "pending",
        "created_at": "2026-06-02T14:00:00Z"
      }
    ],
    "summary": {
      "total": 6, "completed": 2,
      "from_planning": 4, "from_manual": 2
    }
  }
}
```

**新增字段**：`priority` P0/P1/P2, `stage` 阶段名, `source` planning/manual, `summary.from_planning/manual`

---

### 3.3 PATCH /api/todos/{todo_id}/complete - 完成Todo

**成功响应**：
```json
{ "code": 200, "data": { "todo_id": "...", "status": "completed", "completed_at": "2026-06-03T10:30:00Z" } }
```

---

### 3.4 DELETE /api/todos/{todo_id} - 删除Todo

**成功响应**：`{ "code": 200, "message": "删除成功", "data": null }`

---

### 3.5 GET /api/todos/daily-summary - 获取每日任务汇总

**描述**：获取每日任务的完成汇总，供日历和仪表盘使用。

**查询参数**：
| 参数 | 类型 | 必填 | 默认值 | 说明 |
|------|------|------|--------|------|
| start_date | string | 否 | 7天前 | YYYY-MM-DD |
| end_date | string | 否 | 今天 | YYYY-MM-DD |

**成功响应**：
```json
{
  "code": 200, "data": {
    "daily": [
      { "date": "2026-06-03", "total": 2, "completed": 2 },
      { "date": "2026-06-04", "total": 3, "completed": 1 }
    ]
  }
}
```

---

## 4. 接口总览（前端 → 后端映射）

| 前端页面 | 调用的接口 | 说明 |
|----------|-----------|------|
| `/timer` | `POST /api/timer/start` | 开始计时 |
| | `POST /api/timer/pause` / `resume` / `complete` | 控制 |
| | `GET /api/timer/current` | 每秒轮询状态 |
| | `GET /api/timer/today` | 今日记录列表 |
| `/todos` | `GET /api/todos` | 加载列表 |
| | `POST /api/todos` | 新增 |
| | `PATCH /api/todos/{id}/complete` | 勾选 |
| | `DELETE /api/todos/{id}` | 删除 |
| | `GET /api/todos/daily-summary` | 日历用汇总 |
| `/calendar` | `GET /api/todos/daily-summary` | 日任务标记 |
| `/` 首页 | `GET /api/stats/summary` | 专注时长+完成率 |
| | `GET /api/todos/daily-summary` | 今日任务统计 |
| `/reports` | `GET /api/stats/summary` | 统计数据 |

> 人员A的 `/api/dashboard/metrics` 会汇总双方数据后统一返回。

---

## 5. 联调注意事项

1. **番茄钟轮询**：前端每1秒调用 `GET /api/timer/current`
2. **优先级枚举**：P0/P1/P2（大写P+数字），非原来的low/medium/high
3. **来源字段**：source 枚举值为 planning / manual
4. **数据一致性**：完成番茄钟后自动写入记录表
5. **409处理**：番茄钟状态冲突时前端需提示用户

---

## 6. 与人员A的接口协作

### 6.1 数据共享表
| 表名 | 维护人 | 说明 |
|------|--------|------|
| users | 人员A | 用户表 |
| plans | 人员A | 规划表 |
| timers | 人员B | 番茄钟表 |
| pomodoro_records | 人员B | 番茄钟记录表 |
| todos | 人员B | Todo表 |

### 6.2 联调排期
- Day 2下午：番茄钟基础功能
- Day 3下午：Todo + 数据统计
- Day 4下午：完整流程联调