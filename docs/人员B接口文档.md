# 人员B接口文档 - 工具箱模块

**负责人**：人员B
**负责模块**：番茄钟、统计数据、Todo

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
| 409 | 状态冲突（如番茄钟正在运行） |
| 500 | 服务器内部错误 |

---

## 1. 番茄钟模块

### 1.1 POST /api/timer/start - 开始番茄钟

**描述**：开始一个新的番茄钟计时

**请求头**：
```
Content-Type: application/json
Authorization: Bearer {token}
```

**请求体**：
```json
{
  "task_name": "string",       // 选填，任务名称
  "duration_minutes": 25,      // 选填，时长（分钟），默认25
  "tag": "string"              // 选填，标签，如"英语"、"数学"
}
```

**请求示例**：
```bash
curl -X POST http://localhost:8080/api/timer/start \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..." \
  -d '{
    "task_name": "背诵英语单词",
    "duration_minutes": 25,
    "tag": "英语"
  }'
```

**成功响应**：
```json
{
  "code": 200,
  "message": "番茄钟已启动",
  "data": {
    "timer_id": "6d0e8400-e29b-41d4-a716-446655440001",
    "task_name": "背诵英语单词",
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

**字段说明**：
- `timer_id`: 番茄钟唯一标识
- `status`: 状态（running=运行中，paused=暂停，completed=已完成）
- `start_time`: 开始时间（ISO 8601格式）
- `end_time`: 预计结束时间
- `elapsed_seconds`: 已进行时间（秒）
- `remaining_seconds`: 剩余时间（秒）

**错误响应**：
```json
// 已有运行中的番茄钟
{
  "code": 409,
  "message": "已有运行中的番茄钟",
  "data": {
    "current_timer": {...}  // 当前运行的番茄钟信息
  }
}

// 参数错误
{
  "code": 400,
  "message": "时长必须在5-120分钟之间",
  "data": null
}
```

---

### 1.2 POST /api/timer/pause - 暂停番茄钟

**描述**：暂停当前运行的番茄钟

**请求头**：
```
Content-Type: application/json
Authorization: Bearer {token}
```

**请求体**：
```json
{
  "timer_id": "string"  // 必填，番茄钟ID
}
```

**请求示例**：
```bash
curl -X POST http://localhost:8080/api/timer/pause \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..." \
  -d '{
    "timer_id": "6d0e8400-e29b-41d4-a716-446655440001"
  }'
```

**成功响应**：
```json
{
  "code": 200,
  "message": "已暂停",
  "data": {
    "timer_id": "6d0e8400-e29b-41d4-a716-446655440001",
    "status": "paused",
    "elapsed_seconds": 120,
    "remaining_seconds": 1380,
    "end_time": null
  }
}
```

**错误响应**：
```json
// 番茄钟不存在
{
  "code": 404,
  "message": "番茄钟不存在",
  "data": null
}

// 状态不正确（如已完成）
{
  "code": 409,
  "message": "番茄钟已完成，无法暂停",
  "data": null
}
```

---

### 1.3 POST /api/timer/resume - 恢复番茄钟

**描述**：恢复暂停的番茄钟

**请求头**：
```
Content-Type: application/json
Authorization: Bearer {token}
```

**请求体**：
```json
{
  "timer_id": "string"  // 必填，番茄钟ID
}
```

**请求示例**：
```bash
curl -X POST http://localhost:8080/api/timer/resume \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..." \
  -d '{
    "timer_id": "6d0e8400-e29b-41d4-a716-446655440001"
  }'
```

**成功响应**：
```json
{
  "code": 200,
  "message": "已恢复",
  "data": {
    "timer_id": "6d0e8400-e29b-41d4-a716-446655440001",
    "status": "running",
    "elapsed_seconds": 120,
    "remaining_seconds": 1380,
    "end_time": "2026-06-03T10:27:00Z"
  }
}
```

**字段说明**：
- `end_time`: 根据剩余时间重新计算的结束时间

---

### 1.4 POST /api/timer/complete - 完成番茄钟

**描述**：手动完成番茄钟，记录数据

**请求头**：
```
Content-Type: application/json
Authorization: Bearer {token}
```

**请求体**：
```json
{
  "timer_id": "string"  // 必填，番茄钟ID
}
```

**请求示例**：
```bash
curl -X POST http://localhost:8080/api/timer/complete \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..." \
  -d '{
    "timer_id": "6d0e8400-e29b-41d4-a716-446655440001"
  }'
```

**成功响应**：
```json
{
  "code": 200,
  "message": "番茄钟已完成",
  "data": {
    "timer_id": "6d0e8400-e29b-41d4-a716-446655440001",
    "status": "completed",
    "duration_minutes": 25,
    "actual_duration_seconds": 1500,
    "task_name": "背诵英语单词",
    "tag": "英语",
    "completed_at": "2026-06-03T10:25:00Z"
  }
}
```

**字段说明**：
- `actual_duration_seconds`: 实际时长（考虑暂停时间）
- `completed_at`: 完成时间

**后端处理**：
完成番茄钟后，后端会自动将记录写入`pomodoro_records`表，供统计接口使用。

---

### 1.5 GET /api/timer/current - 获取当前番茄钟状态

**描述**：获取用户当前正在运行的或最近完成的番茄钟状态

**请求头**：
```
Authorization: Bearer {token}
```

**查询参数**：无

**请求示例**：
```bash
curl -X GET http://localhost:8080/api/timer/current \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
```

**成功响应（运行中）**：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "timer_id": "6d0e8400-e29b-41d4-a716-446655440001",
    "task_name": "背诵英语单词",
    "duration_minutes": 25,
    "tag": "英语",
    "status": "running",
    "start_time": "2026-06-03T10:00:00Z",
    "end_time": "2026-06-03T10:25:00Z",
    "elapsed_seconds": 120,
    "remaining_seconds": 1380
  }
}
```

**成功响应（无运行中的）**：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "timer_id": null,
    "task_name": null,
    "duration_minutes": null,
    "tag": null,
    "status": null,
    "start_time": null,
    "end_time": null,
    "elapsed_seconds": null,
    "remaining_seconds": null
  }
}
```

**前端使用建议**：
- 前端应定时（每1秒）调用此接口更新显示
- status为null时显示"开始专注"按钮
- status为running时显示计时器和暂停/完成按钮
- status为paused时显示计时器和继续/放弃按钮

---

## 2. 统计数据模块

### 2.1 GET /api/stats/summary - 获取数据摘要

**描述**：获取用户的学习数据统计摘要

**请求头**：
```
Authorization: Bearer {token}
```

**查询参数**：
| 参数 | 类型 | 必填 | 默认值 | 说明 |
|------|------|------|--------|------|
| period | string | 否 | week | 时间范围（week=本周，month=本月，all=全部） |

**请求示例**：
```bash
curl -X GET "http://localhost:8080/api/stats/summary?period=week" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
```

**成功响应**：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "period": "week",
    "total_pomodoros": 15,
    "total_minutes": 375,
    "daily_pomodoros": [3, 2, 4, 3, 2, 1, 0],
    "tags_distribution": {
      "英语": 5,
      "数学": 4,
      "专业课": 6
    },
    "completion_rate": 0.87,
    "average_duration": 25,
    "longest_streak": 3
  }
}
```

**字段说明**：
- `period`: 当前查询的时间范围
- `total_pomodoros`: 总番茄钟数
- `total_minutes`: 总专注时长（分钟）
- `daily_pomodoros`: 每日番茄钟数组，顺序为周一到周日
- `tags_distribution`: 各标签的番茄钟数量分布
- `completion_rate`: 完成率（0-1）
- `average_duration`: 平均时长（分钟）
- `longest_streak`: 最长连续天数

**错误响应**：
```json
// 无数据
{
  "code": 200,
  "message": "success",
  "data": {
    "period": "week",
    "total_pomodoros": 0,
    "total_minutes": 0,
    "daily_pomodoros": [0, 0, 0, 0, 0, 0, 0],
    "tags_distribution": {},
    "completion_rate": 0,
    "average_duration": 0,
    "longest_streak": 0
  }
}
```

---

### 2.2 GET /api/stats/timeline - 获取时间线数据

**描述**：获取指定时间范围的番茄钟记录时间线

**请求头**：
```
Authorization: Bearer {token}
```

**查询参数**：
| 参数 | 类型 | 必填 | 默认值 | 说明 |
|------|------|------|--------|------|
| start_date | string | 否 | 7天前 | 开始日期（YYYY-MM-DD） |
| end_date | string | 否 | 今天 | 结束日期（YYYY-MM-DD） |

**请求示例**：
```bash
curl -X GET "http://localhost:8080/api/stats/timeline?start_date=2026-05-27&end_date=2026-06-03" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
```

**成功响应**：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "period": {
      "start_date": "2026-05-27",
      "end_date": "2026-06-03"
    },
    "records": [
      {
        "date": "2026-06-03",
        "pomodoros": [
          {
            "record_id": "6e0e8400-e29b-41d4-a716-446655440002",
            "timer_id": "6d0e8400-e29b-41d4-a716-446655440001",
            "task_name": "背诵英语单词",
            "duration_minutes": 25,
            "tag": "英语",
            "completed_at": "2026-06-03T10:25:00Z"
          },
          {
            "record_id": "6e0e8400-e29b-41d4-a716-446655440003",
            "timer_id": "6d0e8400-e29b-41d4-a716-446655440004",
            "task_name": "做数学题",
            "duration_minutes": 25,
            "tag": "数学",
            "completed_at": "2026-06-03T11:00:00Z"
          }
        ],
        "total": 2,
        "total_minutes": 50
      },
      {
        "date": "2026-06-02",
        "pomodoros": [
          {
            "record_id": "6e0e8400-e29b-41d4-a716-446655440004",
            "timer_id": "6d0e8400-e29b-41d4-a716-446655440005",
            "task_name": "专业课复习",
            "duration_minutes": 25,
            "tag": "专业课",
            "completed_at": "2026-06-02T15:30:00Z"
          }
        ],
        "total": 1,
        "total_minutes": 25
      }
    ],
    "total_records": 3
  }
}
```

**字段说明**：
- `period`: 查询的时间范围
- `records`: 按日期分组的记录
  - `date`: 日期
  - `pomodoros`: 该日期的番茄钟记录列表
  - `total`: 该日期的番茄钟数
  - `total_minutes`: 该日期的总时长

---

### 2.3 GET /api/stats/trends - 获取趋势数据（可选）

**描述**：获取学习数据的趋势分析

**请求头**：
```
Authorization: Bearer {token}
```

**查询参数**：
| 参数 | 类型 | 必填 | 默认值 | 说明 |
|------|------|------|--------|------|
| days | integer | 否 | 30 | 统计天数 |

**请求示例**：
```bash
curl -X GET "http://localhost:8080/api/stats/trends?days=30" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
```

**成功响应**：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "trend": "up",  // up, down, stable
    "change_percent": 15.5,
    "average_per_day": 3.2,
    "best_day": "2026-06-01",
    "most_productive_tag": "英语"
  }
}
```

---

## 3. Todo模块（P1功能）

### 3.1 POST /api/todos - 创建Todo

**描述**：创建一个新的Todo项

**请求头**：
```
Content-Type: application/json
Authorization: Bearer {token}
```

**请求体**：
```json
{
  "title": "string",           // 必填，标题
  "description": "string",     // 选填，描述
  "due_date": "2026-06-05",    // 选填，截止日期（YYYY-MM-DD）
  "priority": "medium"         // 选填，优先级（low, medium, high），默认medium
}
```

**请求示例**：
```bash
curl -X POST http://localhost:8080/api/todos \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..." \
  -d '{
    "title": "完成英语真题第3套",
    "description": "包括阅读和完形填空",
    "due_date": "2026-06-05",
    "priority": "high"
  }'
```

**成功响应**：
```json
{
  "code": 200,
  "message": "创建成功",
  "data": {
    "todo_id": "6f0e8400-e29b-41d4-a716-446655440001",
    "title": "完成英语真题第3套",
    "description": "包括阅读和完形填空",
    "due_date": "2026-06-05",
    "priority": "high",
    "status": "pending",
    "created_at": "2026-06-03T10:00:00Z"
  }
}
```

---

### 3.2 GET /api/todos - 获取Todo列表

**描述**：获取用户的所有Todo项

**请求头**：
```
Authorization: Bearer {token}
```

**查询参数**：
| 参数 | 类型 | 必填 | 默认值 | 说明 |
|------|------|------|--------|------|
| status | string | 否 | all | 状态过滤（all, pending, completed） |

**请求示例**：
```bash
curl -X GET "http://localhost:8080/api/todos?status=pending" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
```

**成功响应**：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "todos": [
      {
        "todo_id": "6f0e8400-e29b-41d4-a716-446655440001",
        "title": "完成英语真题第3套",
        "description": "包括阅读和完形填空",
        "due_date": "2026-06-05",
        "priority": "high",
        "status": "pending",
        "created_at": "2026-06-03T10:00:00Z"
      },
      {
        "todo_id": "6f0e8400-e29b-41d4-a716-446655440002",
        "title": "背诵50个单词",
        "description": null,
        "due_date": "2026-06-03",
        "priority": "medium",
        "status": "pending",
        "created_at": "2026-06-02T14:00:00Z"
      }
    ],
    "total": 2,
    "completed": 0
  }
}
```

---

### 3.3 PATCH /api/todos/{todo_id}/complete - 完成Todo

**描述**：标记Todo为完成状态

**请求头**：
```
Authorization: Bearer {token}
```

**路径参数**：
| 参数 | 类型 | 说明 |
|------|------|------|
| todo_id | string | Todo ID |

**请求示例**：
```bash
curl -X PATCH http://localhost:8080/api/todos/6f0e8400-e29b-41d4-a716-446655440001/complete \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
```

**成功响应**：
```json
{
  "code": 200,
  "message": "已完成",
  "data": {
    "todo_id": "6f0e8400-e29b-41d4-a716-446655440001",
    "status": "completed",
    "completed_at": "2026-06-03T10:30:00Z"
  }
}
```

---

### 3.4 DELETE /api/todos/{todo_id} - 删除Todo

**描述**：删除指定的Todo项

**请求头**：
```
Authorization: Bearer {token}
```

**路径参数**：
| 参数 | 类型 | 说明 |
|------|------|------|
| todo_id | string | Todo ID |

**请求示例**：
```bash
curl -X DELETE http://localhost:8080/api/todos/6f0e8400-e29b-41d4-a716-446655440001 \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
```

**成功响应**：
```json
{
  "code": 200,
  "message": "删除成功",
  "data": null
}
```

---

## 4. 前端调用示例

### 4.1 番茄钟组件

```typescript
import { useState, useEffect } from 'react';

export default function TimerComponent() {
  const [timer, setTimer] = useState(null);
  const [taskName, setTaskName] = useState('');

  // 定时获取番茄钟状态
  useEffect(() => {
    const fetchTimer = async () => {
      const res = await fetch('/api/timer/current', {
        headers: {
          'Authorization': `Bearer ${localStorage.getItem('token')}`
        }
      });
      const data = await res.json();
      setTimer(data.data);
    };

    fetchTimer();
    const interval = setInterval(fetchTimer, 1000);
    return () => clearInterval(interval);
  }, []);

  // 开始番茄钟
  const startTimer = async () => {
    const res = await fetch('/api/timer/start', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Authorization': `Bearer ${localStorage.getItem('token')}`
      },
      body: JSON.stringify({ task_name: taskName })
    });
    const data = await res.json();
    setTimer(data.data);
  };

  // 格式化剩余时间
  const formatTime = (seconds) => {
    if (!seconds) return '00:00';
    const m = Math.floor(seconds / 60);
    const s = seconds % 60;
    return `${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}`;
  };

  return (
    <div className="p-4">
      {timer?.timer_id ? (
        <div className="text-center">
          <div className="text-6xl font-bold mb-4">
            {formatTime(timer.remaining_seconds)}
          </div>
          <div className="text-gray-600 mb-4">{timer.task_name}</div>
          <div className="flex gap-2 justify-center">
            {timer.status === 'running' && (
              <>
                <button onClick={pauseTimer}>暂停</button>
                <button onClick={completeTimer}>完成</button>
              </>
            )}
            {timer.status === 'paused' && (
              <>
                <button onClick={resumeTimer}>继续</button>
                <button onClick={completeTimer}>放弃</button>
              </>
            )}
          </div>
        </div>
      ) : (
        <div className="space-y-4">
          <input
            className="w-full p-2 border rounded"
            placeholder="任务名称（选填）"
            value={taskName}
            onChange={(e) => setTaskName(e.target.value)}
          />
          <button
            className="w-full bg-blue-500 text-white p-2 rounded"
            onClick={startTimer}
          >
            开始专注
          </button>
        </div>
      )}
    </div>
  );
}
```

### 4.2 数据看板组件

```typescript
import { useState, useEffect } from 'react';
import { BarChart, Bar, XAxis, YAxis, Tooltip, ResponsiveContainer } from 'recharts';

export default function Dashboard() {
  const [stats, setStats] = useState(null);
  const [period, setPeriod] = useState('week');

  useEffect(() => {
    fetch(`/api/stats/summary?period=${period}`, {
      headers: {
        'Authorization': `Bearer ${localStorage.getItem('token')}`
      }
    })
      .then(res => res.json())
      .then(data => setStats(data.data));
  }, [period]);

  if (!stats) return <div>加载中...</div>;

  const chartData = stats.daily_pomodoros.map((count, index) => ({
    day: ['周一', '周二', '周三', '周四', '周五', '周六', '周日'][index],
    value: count
  }));

  return (
    <div className="max-w-4xl mx-auto p-6">
      <div className="flex justify-between items-center mb-6">
        <h1 className="text-2xl font-bold">数据看板</h1>
        <select
          value={period}
          onChange={(e) => setPeriod(e.target.value)}
          className="p-2 border rounded"
        >
          <option value="week">本周</option>
          <option value="month">本月</option>
          <option value="all">全部</option>
        </select>
      </div>

      <div className="grid grid-cols-3 gap-4 mb-6">
        <div className="bg-white p-4 rounded shadow">
          <div className="text-sm text-gray-600">番茄钟数</div>
          <div className="text-2xl font-bold">{stats.total_pomodoros}</div>
        </div>
        <div className="bg-white p-4 rounded shadow">
          <div className="text-sm text-gray-600">总时长</div>
          <div className="text-2xl font-bold">{stats.total_minutes}分钟</div>
        </div>
        <div className="bg-white p-4 rounded shadow">
          <div className="text-sm text-gray-600">完成率</div>
          <div className="text-2xl font-bold">{(stats.completion_rate * 100).toFixed(0)}%</div>
        </div>
      </div>

      <div className="bg-white p-6 rounded shadow">
        <h2 className="text-lg font-bold mb-4">每日番茄钟</h2>
        <ResponsiveContainer width="100%" height={300}>
          <BarChart data={chartData}>
            <XAxis dataKey="day" />
            <YAxis />
            <Tooltip />
            <Bar dataKey="value" fill="#3b82f6" />
          </BarChart>
        </ResponsiveContainer>
      </div>
    </div>
  );
}
```

---

## 5. 联调注意事项

1. **实时更新**：番茄钟状态需前端定时轮询（建议每1秒）
2. **数据一致性**：完成番茄钟后立即调用统计接口更新数据
3. **错误处理**：处理409状态码（状态冲突）
4. **时间格式**：确保前后端时间格式一致（ISO 8601）

---

## 6. 与人员A的接口协作

### 6.1 用户认证

番茄钟接口需要人员A提供的JWT Token认证。

### 6.2 共享数据表

- `users` - 用户表（由人员A维护）
- `timers` - 番茄钟表（人员B维护）
- `pomodoro_records` - 番茄钟记录表（人员B维护）

### 6.3 调度联调时间

建议在以下时间点进行联调：
- Day 2下午：番茄钟基础功能联调
- Day 3下午：数据看板联调
- Day 4下午：完整流程联调