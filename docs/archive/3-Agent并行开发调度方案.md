# 🤖 3-Agent 并行修复调度方案（同步链路修复）

> **用途**：协调3个 AI Agent 并行修复12项同步链路断裂问题
> **创建日期**：2026-06-10 | **替代旧版**：原 Phase 1-3 架构方案（已归档，历史版本见 git log）
> **更新规则**：🔄 动态文档，每次调整分工时更新
> **当前分支**：`feature/agent-integration`（所有 Agent 在此分支上开发）

---

## 0. 背景：为什么要做链路修复

**现状**：Phase 1 功能已全部完成。但逐条跟踪数据流后发现 **6 条链路未真正打通**：

```
已打通:
  AI对话 → plan_tasks(三段结构) ✅
  plan_tasks.daily_recurring → 日历展示 ✅
  plan_tasks.daily_recurring → Todo展示 ✅
  plan_tasks.milestone → 日历高亮 ✅
  Calendar → task_completions(勾选) ✅
  getCurrentPlan() 实时进度计算 ✅

未打通（修复目标）:
  ❌ 手动Todo(有due_date) → 日历不可见
  ❌ 手动Todo → 番茄钟不可选
  ❌ daily_recurring 不可在Todo页删除
  ❌ 日历不能增删改当天任务
  ❌ AI不知晓用户的手动调整
  ❌ 日历响应结构不一致（todo项 vs daily项字段不同）
```

---

## 1. 12项修复的依赖关系总图

```
                    ┌──────────────────────────────────┐
                    │      共享文件冲突约束               │
                    └──────────────────────────────────┘

CalendarService.java ─── 同一文件，必须串行
  Fix 5(日历结构统一) ──→ Fix 4(日历CRUD) ──→ Fix 10(weekly)
       0.3h                  1h                  0.5h
       ╰ 依赖关系: Fix 5 是 Fix 4 的前置条件

MemoryService.java ─────── 同一文件，必须串行
  Fix 6(调整注入) ──→ Fix 7(本周数据) ──→ Fix 8(自笔记)
      0.5h                 1h                   1.5h

todos/page.tsx ─────────── 同一文件，必须串行
  Fix 1(Todo日期) ──→ Fix 3(daily忽略)
      0.3h                0.5h
       ╰ Fix 3 需改 TodoService.java + todos/page.tsx

其他独立文件（可任意并行）:
  timer/page.tsx ───── Fix 2(番茄钟加载全部)      0.3h
  planning/page.tsx ─── Fix 9(分类选择器)          0.8h
  chat/page.tsx ─────── Fix 11(对话标题)           0.3h
  AgentReportService ── Fix 12(Agent报告管道)      1h
```

---

## 2. 三路并行分工方案

### 分工原则

```
Agent A ─── Calendar 路线（后端为主，一条龙）
  负责 CalendarService 所有改动 + 日历 CRUD
  文件: CalendarService.java → CalendarController.java → calendar/page.tsx

Agent B ─── Memory + 后端杂项路线
  负责 MemoryService 深度改造 + 其他后端独立修复
  文件: MemoryService.java → AgentReportService.java → CreateTaskRequest.java

Agent C ─── 前端路线（纯前端，覆盖面最广）
  负责所有前端页面修复（不含日历 CRUD）
  文件: todos/page.tsx → timer/page.tsx → planning/page.tsx → chat/page.tsx
```

### 具体分工表

| Agent | 修复 | 任务描述 | 文件 | 预估 | 依赖 |
|:-----:|:----:|:---------|:-----|:----:|:----:|
| **A** | **Fix 5** | 日历响应结构统一：todo项和daily项字段对齐 | `CalendarService.java` | 0.3h | 无，可最先做 |
| | **Fix 4** | 日历增删改当天任务：新增 POST/PUT/DELETE 端点 + 前端弹窗 | `CalendarController.java` + `calendar/page.tsx` | 1h | 依赖 Fix 5（字段对齐后才可做） |
| | **Fix 10** | weekly 任务接入日历：合入 weekly_schedule 匹配逻辑 | `CalendarService.java` | 0.5h | 无（不同逻辑块，可独立做） |
| | **小计** | | **3项** | **1.8h** | |
| **B** | **Fix 6** | 手动变更注入 System Prompt：读取 adjustments 表最近5条 | `MemoryService.java` | 0.5h | 无，可最先做 |
| | **Fix 7** | 本周执行数据注入 System Prompt：周完成率/连续未完成/周环比/各科时长 | `MemoryService.java` | 1h | 无（不同逻辑块，但同文件串行） |
| | **Fix 8** | 自笔记机制：每5条消息+≥2h触发AI总结更新画像 | `MemoryService.java` + `AgentController.java` | 1.5h | 无（新增方法，不依赖前两个） |
| | **Fix 12** | Agent 报告管道联通：syncToProfile() 合并到 user_profiles | `AgentReportService.java` | 1h | 无，可独立做 |
| | **Fix 9** | 手动编辑分类选择器：新增 taskCategory 字段+前端弹窗（后端部分） | `CreateTaskRequest.java` | 0.3h | 无 |
| | **小计** | | **5项** | **4.3h** | |
| **C** | **Fix 1** | Todo 新建传 due_date：弹窗增加日期选择器 | `todos/page.tsx` | 0.3h | 无，可最先做 |
| | **Fix 3** | daily_recurring 支持忽略：识别 daily_ 前缀 → 写入忽略标记 | `TodoService.java` + `todos/page.tsx` | 0.5h | Fix 1 做完后再做（同文件） |
| | **Fix 2** | 番茄钟加载全部来源 Todo：改 source="all" | `timer/page.tsx` | 0.3h | 无，可独立做 |
| | **Fix 11** | 对话标题自动生成：首条用户消息截取20字 | `chat/page.tsx` | 0.3h | 无 |
| | **Fix 9** | 手动编辑分类选择器（前端部分）：新增 <select> 弹窗 | `planning/page.tsx` | 0.5h | 无 |
| | **小计** | | **5项** | **1.9h** | |

---

## 3. 执行时序图

```
时间轴:  0h       1h        2h        3h        4h
        │         │         │         │         │
Agent A └─Fix 5───┴─Fix 4─────────────┴─Fix 10──┘
        │  0.3h    │  1h               0.5h
        │          │
Agent B └─Fix 6───┴─Fix 7──────────────┴─Fix 8──────────────────┴─Fix 12───┴─Fix 9b──┘
        │  0.5h    │  1h                │  1.5h                 │  1h      │  0.3h
        │    Fix 9b(后端) ─── 0.3h, 可插缝做
        │
Agent C └─Fix 1───┴─Fix 3──┴─Fix 2──┴─Fix 11─┴─Fix 9f(前端)───┘
        │  0.3h    │  0.5h  0.3h   0.3h   0.5h
        │
        │         │         │         │         │
里程碑:      ①日历结构对齐 ②Calendar CRUD ③链路验证  ④AI增强完成  ⑤全部完成
             Fix 5完成    Fix 4完成     Fix 1+2+3    Fix 6+7+8   全部12项
                                       可验证        Fix 12
```

---

## 4. 阶段里程碑与验证标准

### 里程碑 ① — 日历结构对齐（约 0.5h）
```
完成条件: Fix 5 合入
验证方法: 调 GET /api/calendar/phases，检查 daily_tasks 中每项的字段统一
    └─ 每项必须含: id / plan_task_id / title / completed / source / phase_name / estimated_minutes
```

### 里程碑 ② — Calendar CRUD（约 1.5h）
```
完成条件: Fix 4 + Fix 1 + Fix 2 + Fix 3 全部合入
验证方法:
    1. Todo 页新建任务时选了日期 → 日历该日期出现该任务
    2. 日历当天格子点击"+" → 弹窗输入任务名 → 保存后当日显示
    3. 番茄钟任务列表能看到手动添加的任务
    4. Todo 页删除 daily_recurring 任务 → 当天隐藏
    └─ 到此三个工具的手动同步链路全部打通 ✅
```

### 里程碑 ③ — AI 增强完成（约 3.5h）
```
完成条件: Fix 6 + Fix 7 + Fix 8 + Fix 12 合入
验证方法:
    1. 在规划页手动增删改阶段/任务
    2. 去 chat 页发一条消息
    3. 检查 System Prompt 中能看到【近期调整记录】+【本周执行数据】
    └─ 到此 AI 能感知用户的手动操作 ✅
```

### 里程碑 ④ — 全部完成（约 4h）
```
完成条件: 所有 12 项 Fix 合入
验证方法:
    1. 日历字段结构统一 ↔ 前端渲染无异常
    2. weekly 任务按 weekday/weekend 在日历正确出现
    3. 对话列表标题显示首消息摘要而非"新对话"
    4. 定制 Agent 报告生成后 user_profiles.weakness_tags 更新
    └─ 到此所有修复完成 ✅
```

---

## 5. 共享模块修改规则

以下文件被多个 Agent 修改，**必须**遵守以下规则：

| 文件 | 被哪些 Agent 改 | 修改顺序 |
|:-----|:---------------|:---------|
| `CalendarService.java` | Agent A | Agent A 独占，无需协调 |
| `MemoryService.java` | Agent B | Agent B 独占，无需协调 |
| `todos/page.tsx` | Agent C（Fix 1 + Fix 3） | 同一 Agent 顺序做 |
| `TodoService.java` | Agent C（Fix 3） | Agent C 独占 |
| `planning/page.tsx` | Agent C（Fix 9 前端部分） | Agent C 独占 |

> ✅ **没有共享文件冲突**：三个 Agent 改动的文件完全不重叠，**可以全程并行**。

唯一的约束是 **Fix 5 → Fix 4 的依赖关系**（Fix 4 必须在 Fix 5 之后做），但这在 Agent A 内部串行处理，不影响其他 Agent。

---

## 6. 执行前准备

```bash
# 所有 Agent 统一分支
git checkout feature/agent-integration
git pull origin feature/agent-integration

# 每个 Agent 确认工作区干净
git status

# 开始工作
# Agent A: 开始 Fix 5（CalendarService 响应结构统一）
# Agent B: 开始 Fix 6（MemoryService 手动调整注入）
# Agent C: 开始 Fix 1（todos/page.tsx 日期选择器）
```

---

## 7. 完成条件总检查清单

```
□ [x] Fix 1: Todo 新建弹窗有日期选择，选日期后传 due_date
□ [x] Fix 2: 番茄钟任务列表 source="all"，含手动 Todo
□ [x] Fix 3: Todo 页 daily_recurring 项可删除（忽略当天）
□ [x] Fix 4: 日历每天格子有"+"按钮，可增删改当天任务
□ [x] Fix 5: CalendarService 返回字段统一（todo项和daily项一致）
□ [x] Fix 6: System Prompt 含【近期调整记录】（读 adjustments 表）
□ [x] Fix 7: System Prompt 含【本周执行数据】（周完成率/连续未完成/周环比/各科时长）
□ [x] Fix 8: 每5条对话触发AI自笔记（≥2小时间隔）
□ [x] Fix 9: 手动新增任务弹出分类选择器（phase_goal/daily_recurring/milestone）
□ [x] Fix 10: weekly 任务按 weekday_schedule 在日历出现
□ [x] Fix 11: 对话列表显示首消息摘要前20字
□ [x] Fix 12: Agent 报告生成后自动更新 user_profiles
```

---

## 8. 紧急回退方案

```
任何 Agent 出现以下情况，立即暂停并通知其他 Agent：
  1. 编译失败（mvn compile / npm run build 报错）
  2. 合并冲突（git merge 时出现无法解决的冲突）
  3. 发现依赖链中某 Fix 的预估工时偏差超过 100%

回退命令：
  git checkout feature/agent-integration
  git reset --hard HEAD~1        # 回退一个 commit
  # 或
  git revert <commit-hash>       # 安全回退

暂停期间，其他 Agent 继续做无依赖的独立 Fix。
```

---

> **最终目标**：3 路并行，4 小时内完成 8 小时的工作量，打通所有同步链路，让 Todo/日历/番茄钟真实联动，AI 能感知用户的所有手动操作。
