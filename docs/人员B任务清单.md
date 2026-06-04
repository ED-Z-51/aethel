# 人员B任务清单 - 工具箱模块

**负责人**：人员B
**负责模块**：工具箱（前后端）+ 首页导航
**预计工作量**：23小时（独立）+ 8小时（协作）

---

## Sprint 1：基础搭建 + 导航（5小时）

### 前端任务

#### 1.1 首页
**优先级**：P0 | **预计时间**：2小时 | **依赖**：项目初始化

**任务内容**：

创建 `frontend/app/page.tsx`：
```tsx
'use client';

import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import Link from 'next/link';

export default function HomePage() {
  return (
    <div className="min-h-screen flex flex-col">
      <Header />

      <main className="flex-1">
        <section className="py-20 text-center">
          <h1 className="text-4xl font-bold mb-4">以太伙伴 Aethel</h1>
          <p className="text-xl text-gray-600 mb-8">
            以长期目标规划为核心的智能成长工作台
          </p>
          <div className="flex gap-4 justify-center">
            <Button size="lg" asChild>
              <Link href="/agent/chat">开始规划</Link>
            </Button>
            <Button size="lg" variant="outline" asChild>
              <Link href="/tools/dashboard">查看数据</Link>
            </Button>
          </div>
        </section>

        <section className="py-16 bg-gray-50">
          <h2 className="text-2xl font-bold text-center mb-8">核心功能</h2>
          <div className="grid grid-cols-3 gap-8 max-w-4xl mx-auto">
            <Card>
              <CardContent className="p-6 text-center">
                <div className="text-3xl mb-2">💬</div>
                <h3 className="font-bold mb-2">AI对话规划</h3>
                <p className="text-sm text-gray-600">智能分析你的目标，生成个性化规划</p>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="p-6 text-center">
                <div className="text-3xl mb-2">⏱️</div>
                <h3 className="font-bold mb-2">番茄钟</h3>
                <p className="text-sm text-gray-600">专注计时，自动记录学习数据</p>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="p-6 text-center">
                <div className="text-3xl mb-2">📊</div>
                <h3 className="font-bold mb-2">数据看板</h3>
                <p className="text-sm text-gray-600">可视化展示学习进度和成果</p>
              </CardContent>
            </Card>
          </div>
        </section>
      </main>

      <Footer />
    </div>
  );
}
```

**验收标准**：
- [ ] 能显示项目介绍
- [ ] 核心功能卡片能展示
- [ ] 按钮能跳转

---

#### 1.2 导航栏（Header）
**优先级**：P0 | **预计时间**：1小时 | **依赖**：无

**任务内容**：

创建 `frontend/components/layout/Header.tsx`：
```tsx
'use client';

import Link from 'next/link';
import { useUserStore } from '@/lib/store';
import { Button } from '@/components/ui/button';

export default function Header() {
  const { user, logout } = useUserStore();

  return (
    <header className="border-b bg-white">
      <div className="max-w-6xl mx-auto px-4 h-16 flex items-center justify-between">
        <Link href="/" className="text-xl font-bold">以太伙伴</Link>

        <nav className="flex gap-6">
          <Link href="/agent/chat" className="hover:text-blue-600">AI对话</Link>
          <Link href="/agent/plan" className="hover:text-blue-600">我的规划</Link>
          <Link href="/tools/timer" className="hover:text-blue-600">番茄钟</Link>
          <Link href="/tools/dashboard" className="hover:text-blue-600">数据看板</Link>
        </nav>

        <div>
          {user ? (
            <Button variant="ghost" onClick={logout}>退出</Button>
          ) : (
            <Link href="/auth/login">
              <Button>登录</Button>
            </Link>
          )}
        </div>
      </div>
    </header>
  );
}
```

**验收标准**：
- [ ] 能显示所有导航链接
- [ ] 能根据登录状态显示不同按钮
- [ ] 能正确跳转

---

#### 1.3 侧边栏（Sidebar）
**优先级**：P0 | **预计时间**：1小时 | **依赖**：无

**任务内容**：

创建 `frontend/components/layout/Sidebar.tsx`：
```tsx
'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';

const navItems = [
  { label: 'AI对话', href: '/agent/chat', icon: '💬' },
  { label: '我的规划', href: '/agent/plan', icon: '📋' },
  { label: '番茄钟', href: '/tools/timer', icon: '⏱️' },
  { label: 'Todo', href: '/tools/todo', icon: '✅' },
  { label: '数据看板', href: '/tools/dashboard', icon: '📊' },
];

export default function Sidebar() {
  const pathname = usePathname();

  return (
    <aside className="w-64 border-r h-screen sticky top-0">
      <div className="p-4">
        <h2 className="font-bold mb-4">以太伙伴</h2>
        <nav className="space-y-2">
          {navItems.map(item => (
            <Link
              key={item.href}
              href={item.href}
              className={`flex items-center gap-3 px-4 py-2 rounded-lg ${
                pathname === item.href ? 'bg-blue-50 text-blue-600' : 'hover:bg-gray-50'
              }`}
            >
              <span>{item.icon}</span>
              <span>{item.label}</span>
            </Link>
          ))}
        </nav>
      </div>
    </aside>
  );
}
```

**验收标准**：
- [ ] 能显示所有导航项
- [ ] 能高亮当前页面

---

#### 1.4 路由配置
**优先级**：P0 | **预计时间**：1小时 | **依赖**：无

**任务内容**：

在 `frontend/app/layout.tsx` 中配置全局布局：
```tsx
import Header from '@/components/layout/Header';

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="zh-CN">
      <body>
        <Header />
        {children}
      </body>
    </html>
  );
}
```

**验收标准**：
- [ ] 所有页面能正确路由
- [ ] Header在所有页面显示

---

### Sprint 1 小结

- [ ] 首页完成
- [ ] 导航栏完成
- [ ] 路由配置完成

---

## Sprint 2：番茄钟（7小时）

### 后端任务

#### 2.1 Timer表设计
**优先级**：P0 | **预计时间**：0.5小时 | **依赖**：无

**任务内容**：

创建 `src/main/java/com/aethel/entity/Timer.java`：
```java
package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("timers")
public class Timer {
    @TableId(type = IdType.ASSIGN_UUID)
    private String timerId;

    private String userId;
    private String taskName;
    private String tag;
    private Integer durationMinutes;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String status; // running, paused, completed
    private Integer elapsedSeconds;
    private LocalDateTime createdAt;
}
```

在 `src/main/resources/db/schema.sql` 中添加：
```sql
CREATE TABLE IF NOT EXISTS timers (
    timer_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    task_name VARCHAR(100),
    tag VARCHAR(50),
    duration_minutes INTEGER DEFAULT 25,
    start_time TIMESTAMP,
    end_time TIMESTAMP,
    status VARCHAR(20) DEFAULT 'running',
    elapsed_seconds INTEGER DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(user_id)
);

CREATE TABLE IF NOT EXISTS pomodoro_records (
    record_id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    timer_id VARCHAR(36),
    task_name VARCHAR(100),
    tag VARCHAR(50),
    duration_minutes INTEGER,
    completed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(user_id)
);
```

**验收标准**：
- [ ] 表结构创建成功
- [ ] 能执行迁移

---

#### 2.2 POST /api/timer/start - 开始番茄钟
**优先级**：P0 | **预计时间**：1小时 | **依赖**：Timer表

**任务内容**：

创建 `src/main/java/com/aethel/controller/TimerController.java`：
```java
package com.aethel.controller;

import com.aethel.dto.request.StartTimerRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.service.TimerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "番茄钟", description = "番茄钟相关接口")
@RestController
@RequestMapping("/api/timer")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class TimerController {

    private final TimerService timerService;

    @Operation(summary = "开始番茄钟")
    @PostMapping("/start")
    public ApiResponse<?> startTimer(@RequestBody StartTimerRequest request) {
        return timerService.startTimer(request);
    }

    @Operation(summary = "暂停番茄钟")
    @PostMapping("/pause")
    public ApiResponse<?> pauseTimer(@RequestBody Map<String, String> request) {
        return timerService.pauseTimer(request.get("timerId"));
    }

    @Operation(summary = "恢复番茄钟")
    @PostMapping("/resume")
    public ApiResponse<?> resumeTimer(@RequestBody Map<String, String> request) {
        return timerService.resumeTimer(request.get("timerId"));
    }

    @Operation(summary = "完成番茄钟")
    @PostMapping("/complete")
    public ApiResponse<?> completeTimer(@RequestBody Map<String, String> request) {
        return timerService.completeTimer(request.get("timerId"));
    }

    @Operation(summary = "获取当前番茄钟状态")
    @GetMapping("/current")
    public ApiResponse<?> getCurrentTimer() {
        return timerService.getCurrentTimer();
    }
}
```

创建 `src/main/java/com/aethel/service/TimerService.java`：
```java
package com.aethel.service;

import com.aethel.dto.request.StartTimerRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.entity.Timer;
import com.aethel.mapper.TimerMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class TimerService {

    private final TimerMapper timerMapper;

    public ApiResponse<?> startTimer(StartTimerRequest request) {
        // 检查是否有运行中的番茄钟
        Timer runningTimer = timerMapper.findRunningTimer();
        if (runningTimer != null) {
            return ApiResponse.error("已有运行中的番茄钟");
        }

        // 创建新番茄钟
        Timer timer = new Timer();
        timer.setUserId(getCurrentUserId()); // 从JWT获取
        timer.setTaskName(request.getTaskName());
        timer.setTag(request.getTag());
        timer.setDurationMinutes(request.getDurationMinutes() != null ? request.getDurationMinutes() : 25);
        timer.setStartTime(LocalDateTime.now());
        timer.setEndTime(LocalDateTime.now().plusMinutes(timer.getDurationMinutes()));
        timer.setStatus("running");
        timer.setElapsedSeconds(0);
        timer.setCreatedAt(LocalDateTime.now());

        timerMapper.insert(timer);

        Map<String, Object> data = new HashMap<>();
        data.put("timer_id", timer.getTimerId());
        data.put("status", timer.getStatus());
        data.put("start_time", timer.getStartTime());
        data.put("end_time", timer.getEndTime());
        data.put("elapsed_seconds", 0);
        data.put("remaining_seconds", timer.getDurationMinutes() * 60);

        return ApiResponse.success(data);
    }

    public ApiResponse<?> pauseTimer(String timerId) {
        Timer timer = timerMapper.selectById(timerId);
        if (timer == null) {
            return ApiResponse.error("番茄钟不存在");
        }

        timer.setStatus("paused");
        timer.setElapsedSeconds((int) java.time.Duration.between(timer.getStartTime(), LocalDateTime.now()).getSeconds());
        timerMapper.updateById(timer);

        return ApiResponse.success(Map.of(
            "timer_id", timerId,
            "status", "paused",
            "elapsed_seconds", timer.getElapsedSeconds()
        ));
    }

    public ApiResponse<?> resumeTimer(String timerId) {
        Timer timer = timerMapper.selectById(timerId);
        if (timer == null) {
            return ApiResponse.error("番茄钟不存在");
        }

        timer.setStatus("running");
        timer.setEndTime(LocalDateTime.now().plusSeconds((timer.getDurationMinutes() * 60) - timer.getElapsedSeconds()));
        timerMapper.updateById(timer);

        return ApiResponse.success(Map.of(
            "timer_id", timerId,
            "status", "running",
            "end_time", timer.getEndTime()
        ));
    }

    public ApiResponse<?> completeTimer(String timerId) {
        Timer timer = timerMapper.selectById(timerId);
        if (timer == null) {
            return ApiResponse.error("番茄钟不存在");
        }

        timer.setStatus("completed");
        timerMapper.updateById(timer);

        // 记录到pomodoro_records
        // ... 实现记录逻辑

        return ApiResponse.success(Map.of(
            "timer_id", timerId,
            "status", "completed",
            "duration_minutes", timer.getDurationMinutes()
        ));
    }

    public ApiResponse<?> getCurrentTimer() {
        Timer timer = timerMapper.findRunningTimer();
        if (timer == null) {
            return ApiResponse.success(null);
        }

        int elapsed = (int) java.time.Duration.between(timer.getStartTime(), LocalDateTime.now()).getSeconds();
        int remaining = timer.getDurationMinutes() * 60 - elapsed;

        return ApiResponse.success(Map.of(
            "timer_id", timer.getTimerId(),
            "task_name", timer.getTaskName(),
            "duration_minutes", timer.getDurationMinutes(),
            "status", timer.getStatus(),
            "start_time", timer.getStartTime(),
            "end_time", timer.getEndTime(),
            "elapsed_seconds", elapsed,
            "remaining_seconds", Math.max(0, remaining)
        ));
    }

    private String getCurrentUserId() {
        // 从JWT中获取用户ID
        return "user-id"; // 临时实现
    }
}
```

**验收标准**：
- [ ] 能开始计时
- [ ] 返回正确的timer_id

---

#### 2.3-2.6 其他番茄钟接口

类似方式实现pause、resume、complete、current接口。

---

### 前端任务

#### 2.7 番茄钟界面
**优先级**：P0 | **预计时间**：2小时 | **依赖**：current接口

**任务内容**：

创建 `frontend/app/tools/timer/page.tsx`：
```tsx
'use client';

import { useState, useEffect } from 'react';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';

export default function TimerPage() {
  const [timer, setTimer] = useState<any>(null);
  const [taskName, setTaskName] = useState('');

  useEffect(() => {
    const fetchTimer = async () => {
      try {
        const res = await fetch('http://localhost:8080/api/timer/current', {
          headers: { 'Authorization': `Bearer ${localStorage.getItem('token')}` }
        });
        const data = await res.json();
        setTimer(data.data);
      } catch (error) {
        console.error(error);
      }
    };

    fetchTimer();
    const interval = setInterval(fetchTimer, 1000);
    return () => clearInterval(interval);
  }, []);

  const startTimer = async () => {
    try {
      const res = await fetch('http://localhost:8080/api/timer/start', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${localStorage.getItem('token')}`
        },
        body: JSON.stringify({ task_name: taskName })
      });
      const data = await res.json();
      setTimer(data.data);
    } catch (error) {
      alert('启动失败');
    }
  };

  const formatTime = (seconds: number) => {
    if (!seconds) return '00:00';
    const m = Math.floor(seconds / 60);
    const s = seconds % 60;
    return `${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}`;
  };

  return (
    <div className="max-w-2xl mx-auto py-8">
      <Card>
        <CardHeader>
          <CardTitle>番茄钟</CardTitle>
        </CardHeader>
        <CardContent>
          {timer?.timer_id ? (
            <div className="text-center">
              <div className="text-6xl font-bold mb-4">
                {formatTime(timer.remaining_seconds)}
              </div>
              <div className="text-gray-600 mb-4">{timer.task_name || '未命名任务'}</div>
              <div className="flex gap-2 justify-center">
                {timer.status === 'running' && (
                  <>
                    <Button onClick={() => {/* pause */}}>暂停</Button>
                    <Button onClick={() => {/* complete */}}>完成</Button>
                  </>
                )}
                {timer.status === 'paused' && (
                  <>
                    <Button onClick={() => {/* resume */}}>继续</Button>
                    <Button onClick={() => {/* complete */}}>放弃</Button>
                  </>
                )}
              </div>
            </div>
          ) : (
            <div className="space-y-4">
              <Input
                placeholder="任务名称（选填）"
                value={taskName}
                onChange={(e) => setTaskName(e.target.value)}
              />
              <Button onClick={startTimer} className="w-full">开始专注</Button>
            </div>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
```

**验收标准**：
- [ ] 能显示计时器
- [ ] 能开始/暂停/继续/完成
- [ ] 时间实时更新

---

### Sprint 2 小结

- [ ] 番茄钟后端完成
- [ ] 番茄钟前端完成
- [ ] 功能完整可用

---

## Sprint 3：统计与看板（7.5小时）

### 后端任务

#### 3.1 Stats相关接口
**优先级**：P0 | **预计时间**：3小时 | **依赖**：无

**任务内容**：

创建 `src/main/java/com/aethel/controller/StatsController.java`：
```java
package com.aethel.controller;

import com.aethel.dto.response.ApiResponse;
import com.aethel.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "统计", description = "统计数据相关接口")
@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class StatsController {

    private final StatsService statsService;

    @Operation(summary = "获取数据摘要")
    @GetMapping("/summary")
    public ApiResponse<?> getSummary(@RequestParam(defaultValue = "week") String period) {
        return statsService.getSummary(period);
    }

    @Operation(summary = "获取时间线")
    @GetMapping("/timeline")
    public ApiResponse<?> getTimeline(
        @RequestParam String startDate,
        @RequestParam String endDate
    ) {
        return statsService.getTimeline(startDate, endDate);
    }
}
```

实现StatsService，查询pomodoro_records表并聚合数据。

**验收标准**：
- [ ] 能返回正确的统计数据
- [ ] 支持按week/month/all查询

---

### 前端任务

#### 3.4 数据看板页面
**优先级**：P0 | **预计时间**：2小时 | **依赖**：summary接口

**任务内容**：

创建 `frontend/app/tools/dashboard/page.tsx`：
```tsx
'use client';

import { useState, useEffect } from 'react';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import {
  BarChart,
  Bar,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  ResponsiveContainer
} from 'recharts';

export default function DashboardPage() {
  const [stats, setStats] = useState<any>(null);
  const [period, setPeriod] = useState('week');

  useEffect(() => {
    fetch(`http://localhost:8080/api/stats/summary?period=${period}`, {
      headers: { 'Authorization': `Bearer ${localStorage.getItem('token')}` }
    })
      .then(res => res.json())
      .then(data => setStats(data.data));
  }, [period]);

  if (!stats) return <div>加载中...</div>;

  const chartData = stats.daily_pomodoros?.map((count: number, index: number) => ({
    day: ['周一', '周二', '周三', '周四', '周五', '周六', '周日'][index],
    value: count
  }));

  return (
    <div className="max-w-4xl mx-auto py-8 space-y-6">
      <div className="flex justify-between items-center">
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

      <div className="grid grid-cols-3 gap-4">
        <Card>
          <CardContent className="p-4">
            <div className="text-sm text-gray-600">番茄钟数</div>
            <div className="text-2xl font-bold">{stats.total_pomodoros}</div>
          </CardContent>
        </Card>
        <Card>
          <CardContent className="p-4">
            <div className="text-sm text-gray-600">总时长</div>
            <div className="text-2xl font-bold">{stats.total_minutes}分钟</div>
          </CardContent>
        </Card>
        <Card>
          <CardContent className="p-4">
            <div className="text-sm text-gray-600">平均时长</div>
            <div className="text-2xl font-bold">{stats.average_duration?.toFixed(1)}分钟</div>
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>每日番茄钟</CardTitle>
        </CardHeader>
        <CardContent>
          <ResponsiveContainer width="100%" height={300}>
            <BarChart data={chartData}>
              <CartesianGrid strokeDasharray="3 3" />
              <XAxis dataKey="day" />
              <YAxis />
              <Tooltip />
              <Bar dataKey="value" fill="#3b82f6" />
            </BarChart>
          </ResponsiveContainer>
        </CardContent>
      </Card>
    </div>
  );
}
```

**验收标准**：
- [ ] 能展示统计数据
- [ ] 能切换时间范围
- [ ] 图表正确显示

---

### Sprint 3 小结

- [ ] 统计数据后端完成
- [ ] 数据看板页面完成
- [ ] 图表正确展示

---

## Sprint 4：Todo（3.5小时，P1功能）

### 后端任务 & 前端任务

实现Todo相关的CRUD接口和页面。字段需支持：priority(P0/P1/P2), stage, source(planning/manual)。

**新增接口**：
- `GET /api/timer/today` - 获取今日番茄钟记录及汇总
- `GET /api/todos/daily-summary` - 获取每日任务完成汇总（供日历使用）

**验收标准**：
- [ ] 能添加Todo（含 priority/stage/source）
- [ ] 能标记完成
- [ ] 能显示列表

---

### Sprint 4 小结

- [ ] Todo功能完成（如时间允许）

---

## 协作任务（8小时）

| 任务 | 预计时间 | 说明 |
|------|----------|------|
| 项目初始化 | 1h | Day 1上午，两人一起 |
| API联调 | 3h | 每日vibe coding时间 |
| Bug修复 | 2h | Day 4-5 |
| 部署上线 | 1h | Day 5 |
| 展示准备 | 1h | Day 6-7 |

---

## 最终检查清单

- [ ] 所有P0功能完成
- [ ] 与人员A的接口能正常联调
- [ ] 前端页面能正常跳转
- [ ] 无阻塞性bug
- [ ] 演示流程能跑通