# 人员A接口文档 - 规划Agent模块

**负责人**：人员A
**负责模块**：用户认证、规划Agent、记忆系统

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

## 1. 用户认证模块

### 1.1 POST /api/auth/register - 用户注册

**描述**：注册新用户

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

**请求示例**：
```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "username": "student001",
    "password": "password123",
    "email": "student@example.com"
  }'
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

**错误响应示例**：
```json
// 用户名已存在
{
  "code": 400,
  "message": "用户名已存在",
  "data": null
}

// 参数错误
{
  "code": 400,
  "message": "用户名长度必须在3-20字符之间",
  "data": null
}
```

---

### 1.2 POST /api/auth/login - 用户登录

**描述**：用户登录并获取JWT Token

**请求体**：
```json
{
  "username": "string",  // 必填
  "password": "string"   // 必填
}
```

**请求示例**：
```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{
    "username": "student001",
    "password": "password123"
  }'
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
// 用户名或密码错误
{
  "code": 401,
  "message": "用户名或密码错误",
  "data": null
}
```

**Token使用说明**：
- 登录成功后，前端将token存储在localStorage
- 后续需要认证的接口在请求头中携带：`Authorization: Bearer {token}`
- Token有效期：7天（可配置）

---

## 2. 规划Agent模块

### 2.1 POST /api/agent/chat - AI对话

**描述**：与AI规划助手进行对话

**请求头**：
```
Content-Type: application/json
Authorization: Bearer {token}
```

**请求体**：
```json
{
  "message": "string"  // 用户消息
}
```

**请求示例**：
```bash
curl -X POST http://localhost:8080/api/agent/chat \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..." \
  -d '{
    "message": "我考研英语，目标80分，每天最多3小时"
  }'
```

**成功响应**：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "reply": "好的，我了解了。你的目标是考研英语达到80分，每天可投入3小时。建议按以下阶段规划...",
    "is_suggestion": false,
    "suggestion_id": null
  }
}
```

**错误响应**：
```json
// 未登录
{
  "code": 401,
  "message": "未登录",
  "data": null
}

// 大模型调用失败
{
  "code": 500,
  "message": "AI服务暂时不可用",
  "data": null
}
```

**字段说明**：
- `reply`: AI回复内容
- `is_suggestion`: 是否为调整建议
- `suggestion_id`: 建议ID（如有）

---

### 2.2 POST /api/agent/generate-plan - 生成规划

**描述**：根据用户输入生成长期规划

**请求头**：
```
Content-Type: application/json
Authorization: Bearer {token}
```

**请求体**：
```json
{
  "goal": "string",           // 必填，目标描述
  "duration_weeks": 12,       // 必填，预计周期（周）
  "daily_hours": 3,           // 必填，每天可用时间（小时）
  "current_level": "string"   // 选填，当前水平描述
}
```

**请求示例**：
```bash
curl -X POST http://localhost:8080/api/agent/generate-plan \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..." \
  -d '{
    "goal": "考研英语，目标80分",
    "duration_weeks": 12,
    "daily_hours": 3,
    "current_level": "英语四级500分"
  }'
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
            "estimated_minutes": 30
          },
          {
            "task_id": "690e8400-e29b-41d4-a716-446655440004",
            "title": "每周完成2套真题阅读",
            "type": "weekly",
            "estimated_minutes": 120
          },
          {
            "task_id": "6a0e8400-e29b-41d4-a716-446655440005",
            "title": "完成语法专项训练",
            "type": "milestone",
            "estimated_minutes": 300
          }
        ]
      },
      {
        "phase_id": "670e8400-e29b-41d4-a716-446655440006",
        "name": "第二阶段：能力提升（第5-8周）",
        "week_start": 5,
        "week_end": 8,
        "description": "强化阅读和写作能力，熟悉题型",
        "tasks": [...]
      },
      {
        "phase_id": "670e8400-e29b-41d4-a716-446655440007",
        "name": "第三阶段：冲刺模拟（第9-12周）",
        "week_start": 9,
        "week_end": 12,
        "description": "全真模拟，查漏补缺",
        "tasks": [...]
      }
    ],
    "created_at": "2026-06-03T10:00:00Z"
  }
}
```

**字段说明**：
- `plan_id`: 规划唯一标识
- `status`: 规划状态（active=进行中，paused=暂停，completed=完成）
- `phases`: 阶段列表
  - `phase_id`: 阶段ID
  - `name`: 阶段名称
  - `week_start/week_end`: 起止周数
  - `description`: 阶段描述
  - `tasks`: 任务列表
    - `type`: 任务类型（daily=每日，weekly=每周，milestone=里程碑）
    - `estimated_minutes`: 预计用时（分钟）

---

### 2.3 GET /api/plans/current - 获取当前规划

**描述**：获取用户的当前活跃规划

**请求头**：
```
Authorization: Bearer {token}
```

**查询参数**：无

**请求示例**：
```bash
curl -X GET http://localhost:8080/api/plans/current \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
```

**成功响应**：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "plan_id": "660e8400-e29b-41d4-a716-446655440001",
    "goal": "考研英语，目标80分",
    "status": "active",
    "phases": [...],  // 同generate-plan响应
    "current_phase": {
      "phase_id": "670e8400-e29b-41d4-a716-446655440002",
      "name": "第一阶段：基础夯实（第1-4周）",
      "progress": 0.25,
      "week_start": 1,
      "week_end": 4
    },
    "created_at": "2026-06-03T10:00:00Z",
    "updated_at": "2026-06-03T10:00:00Z"
  }
}
```

**字段说明**：
- `current_phase`: 当前所在阶段
  - `progress`: 当前进度（0-1）

**错误响应**：
```json
// 无规划
{
  "code": 404,
  "message": "暂无规划",
  "data": null
}
```

---

### 2.4 POST /api/plans/adjust - 请求调整规划

**描述**：用户请求调整当前规划，AI生成调整建议

**请求头**：
```
Content-Type: application/json
Authorization: Bearer {token}
```

**请求体**：
```json
{
  "plan_id": "string",     // 必填，规划ID
  "reason": "string"       // 必填，调整原因
}
```

**请求示例**：
```bash
curl -X POST http://localhost:8080/api/plans/adjust \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..." \
  -d '{
    "plan_id": "660e8400-e29b-41d4-a716-446655440001",
    "reason": "最近学校有考试，每天只能投入2小时"
  }'
```

**成功响应**：
```json
{
  "code": 200,
  "message": "调整建议已生成",
  "data": {
    "adjustment_id": "6b0e8400-e29b-41d4-a716-446655440008",
    "plan_id": "660e8400-e29b-41d4-a716-446655440001",
    "original_plan": {...},  // 原始规划（完整）
    "suggested_changes": [
      {
        "type": "reduce_task",
        "phase_id": "670e8400-e29b-41d4-a716-446655440002",
        "task_id": "680e8400-e29b-41d4-a716-446655440003",
        "description": "每日背诵词汇从50个减到30个",
        "new_value": {
          "title": "每日背诵30个核心词汇",
          "estimated_minutes": 20
        }
      },
      {
        "type": "extend_phase",
        "phase_id": "670e8400-e29b-41d4-a716-446655440002",
        "description": "第一阶段延长2周，确保基础打牢",
        "new_value": {
          "week_end": 6,
          "name": "第一阶段：基础夯实（第1-6周）"
        }
      }
    ],
    "reasoning": "根据你的情况，建议减少每日词汇量，从50个减到30个，同时延长第一阶段2周。这样既保证基础扎实，又不至于压力过大。",
    "created_at": "2026-06-03T10:00:00Z"
  }
}
```

**字段说明**：
- `adjustment_id`: 调整建议ID
- `suggested_changes`: 建议的变更列表
  - `type`: 变更类型（reduce_task=减少任务，extend_phase=延长阶段，add_task=添加任务）
- `reasoning`: AI给出的理由

---

### 2.5 POST /api/plans/adjust/accept - 采纳调整建议

**描述**：用户采纳AI的调整建议，应用变更

**请求头**：
```
Content-Type: application/json
Authorization: Bearer {token}
```

**请求体**：
```json
{
  "adjustment_id": "string"  // 必填，调整建议ID
}
```

**请求示例**：
```bash
curl -X POST http://localhost:8080/api/plans/adjust/accept \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..." \
  -d '{
    "adjustment_id": "6b0e8400-e29b-41d4-a716-446655440008"
  }'
```

**成功响应**：
```json
{
  "code": 200,
  "message": "调整已应用",
  "data": {
    "plan_id": "660e8400-e29b-41d4-a716-446655440001",
    "updated_phases": [...],  // 更新后的阶段列表
    "updated_at": "2026-06-03T10:00:00Z",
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

## 3. 记忆系统模块

### 3.1 GET /api/memory/recent - 获取最近对话

**描述**：获取用户最近的对话历史，用于上下文记忆

**请求头**：
```
Authorization: Bearer {token}
```

**查询参数**：
| 参数 | 类型 | 必填 | 默认值 | 说明 |
|------|------|------|--------|------|
| limit | integer | 否 | 10 | 返回的对话数量 |

**请求示例**：
```bash
curl -X GET "http://localhost:8080/api/memory/recent?limit=5" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
```

**成功响应**：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "conversations": [
      {
        "conversation_id": "6c0e8400-e29b-41d4-a716-446655440009",
        "created_at": "2026-06-03T09:30:00Z",
        "messages": [
          {
            "role": "user",
            "content": "我考研英语，目标80分"
          },
          {
            "role": "assistant",
            "content": "好的，我了解了。你的目标是考研英语达到80分..."
          }
        ]
      },
      {
        "conversation_id": "6c0e8400-e29b-41d4-a716-446655440010",
        "created_at": "2026-06-02T14:20:00Z",
        "messages": [
          {
            "role": "user",
            "content": "今天很累，能不能调整一下计划"
          },
          {
            "role": "assistant",
            "content": "理解你的情况。建议今天可以适当减少任务量..."
          }
        ]
      }
    ],
    "total": 2
  }
}
```

**字段说明**：
- `conversations`: 对话列表
  - `conversation_id`: 对话ID
  - `messages`: 消息列表
    - `role`: 角色（user/assistant）
    - `content`: 消息内容
- `total`: 总对话数

---

## 4. 前端调用示例

### 4.1 使用fetch调用

```typescript
// 登录
const login = async (username: string, password: string) => {
  const res = await fetch('http://localhost:8080/api/auth/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password })
  });
  const data = await res.json();
  if (data.code === 200) {
    localStorage.setItem('token', data.data.token);
    localStorage.setItem('user', JSON.stringify(data.data.user));
  }
  return data;
};

// 调用AI对话
const chat = async (message: string) => {
  const token = localStorage.getItem('token');
  const res = await fetch('http://localhost:8080/api/agent/chat', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'Authorization': `Bearer ${token}`
    },
    body: JSON.stringify({ message })
  });
  const data = await res.json();
  return data.data.reply;
};
```

### 4.2 使用axios调用

```typescript
import axios from 'axios';

const api = axios.create({
  baseURL: 'http://localhost:8080/api',
});

// 请求拦截器：自动添加token
api.interceptors.request.use((config) => {
  const token = localStorage.getItem('token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

// 登录
const login = async (username: string, password: string) => {
  const res = await api.post('/auth/login', { username, password });
  if (res.data.code === 200) {
    localStorage.setItem('token', res.data.data.token);
  }
  return res.data;
};
```

---

## 5. 联调注意事项

1. **跨域问题**：后端需要配置CORS
2. **Token存储**：使用localStorage存储token
3. **错误处理**：统一处理401错误，跳转登录页
4. **超时处理**：大模型接口可能较慢，建议设置超时时间
5. **请求重试**：大模型接口失败时可考虑重试

---

## 6. 与人员B的接口协作

### 6.1 番茄钟数据联动

当用户完成番茄钟时，人员B的后端会调用以下接口（如需实现）：

```
POST /api/plans/timer-completed
通知规划系统用户完成了番茄钟
```

### 6.2 共享数据

双方都需要访问的数据库表：
- `users` - 用户表（共同维护）
- `plans` - 规划表（人员A维护）

### 6.3 调度联调时间

建议在以下时间点进行联调：
- Day 2下午：对话功能联调
- Day 3下午：规划展示联调
- Day 4下午：完整流程联调