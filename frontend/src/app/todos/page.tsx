"use client"

import { useState, useEffect, useCallback } from "react"
import { AppLayout } from "@/components/app-layout"
import { CheckSquare, Plus, Circle, Kanban, Filter, X, LoaderCircle, Clock } from "lucide-react"
import { todoApi, timerApi, planningApi, calendarApi, type TodoItem, type TodoListData } from "@/lib/api"
import { useAuthStore } from "@/lib/store"

export default function TodosPage() {
  const { isLoggedIn, restoreSession } = useAuthStore()

  const [todos, setTodos] = useState<TodoItem[]>([])
  const [summary, setSummary] = useState<TodoListData["summary"] | null>(null)
  const [filter, setFilter] = useState<"all" | "planning" | "manual" | "daily_recurring">("all")
  const [showFilter, setShowFilter] = useState(false)
  const [loading, setLoading] = useState(true)

  // 番茄钟进度：taskId → 实际专注分钟数
  const [pomodoroMinutes, setPomodoroMinutes] = useState<Record<string, number>>({})

  // 新增弹窗
  const [showNew, setShowNew] = useState(false)
  const [newTitle, setNewTitle] = useState("")
  const [newPriority, setNewPriority] = useState("P1")
  const [newStage, setNewStage] = useState("")
  // Fix 1: 日期选择
  const [newDueDate, setNewDueDate] = useState(new Date().toISOString().substring(0, 10))
  // 可选阶段列表
  const [stageOptions, setStageOptions] = useState<string[]>([])

  useEffect(() => {
    restoreSession()
  }, [restoreSession])

  // 获取规划阶段列表（供新增任务的阶段下拉使用）
  const fetchStages = useCallback(async () => {
    try {
      const res = await planningApi.getCurrent()
      if (res.code === 200 && res.data) {
        const data = res.data as any
        const stages: string[] = (data.phases || []).map((p: any) => p.name || "")
        stages.push("其他")
        setStageOptions(stages)
      }
    } catch { /* 无规划 */ }
  }, [])

  useEffect(() => {
    if (isLoggedIn) {
      fetchTodos()
      fetchStages()
      fetchPomodoroProgress()
    }
  }, [isLoggedIn, filter, fetchStages])

  /** 获取番茄钟专注时长（按任务ID汇总） */
  const fetchPomodoroProgress = async () => {
    try {
      const todayRes = await timerApi.getToday()
      if (todayRes.code === 200 && todayRes.data) {
        const minutes: Record<string, number> = {}
        for (const session of (todayRes.data as any).sessions || []) {
          if (session.task_id) {
            const taskId = session.task_id
            const durationMin = Math.round((session.duration_seconds || 0) / 60)
            minutes[taskId] = (minutes[taskId] || 0) + durationMin
          }
        }
        setPomodoroMinutes(minutes)
      }
    } catch { /* 静默 */ }
  }

  const fetchTodos = async () => {
    setLoading(true)
    const source = filter === "all" ? "all" : filter
    const today = new Date().toISOString().substring(0, 10)
    const res = await todoApi.list({ source, date: today })
    if (res.code === 200 && res.data) {
      setTodos(res.data.todos)
      setSummary(res.data.summary)
    }
    setLoading(false)
  }

  const handleToggle = async (todo: TodoItem) => {
    if (todo.source === "daily_recurring" && (todo as any).plan_task_id) {
      // daily_recurring 通过 task_completions API 切换完成/未完成
      const newCompleted = todo.status !== "completed"
      const res = await calendarApi.toggleCompletion((todo as any).plan_task_id, newCompleted, (todo as any).due_date || undefined)
      if (res.code === 200) fetchTodos()
      return
    }
    const res = await todoApi.complete(todo.todo_id)
    if (res.code === 200) {
      fetchTodos()
    }
  }

  const handleDelete = async (todoId: string) => {
    const res = await todoApi.delete(todoId)
    if (res.code === 200) {
      fetchTodos()
    }
  }

  const handleCreate = async () => {
    if (!newTitle.trim()) return
    const res = await todoApi.create({
      title: newTitle.trim(),
      priority: newPriority,
      stage: newStage || undefined,
      source: "manual",
      due_date: newDueDate,
    })
    if (res.code === 200) {
      setNewTitle("")
      setNewPriority("P1")
      setNewStage("")
      setNewDueDate(new Date().toISOString().substring(0, 10))
      setShowNew(false)
      fetchTodos()
    } else {
      alert(res.message || "创建失败")
    }
  }

  const filteredTodos =
    filter === "all" ? todos : todos.filter((t) => t.source === filter)

  const progress = todos.filter((t) => t.status === "completed").length
  const total = todos.length

  const priorityColors: Record<string, string> = {
    P0: "text-red-500 bg-red-500/10",
    P1: "text-yellow-500 bg-yellow-500/10",
    P2: "text-green-500 bg-green-500/10",
  }

  if (!isLoggedIn) {
    return (
      <AppLayout>
        <div className="p-6 text-center py-20">
          <CheckSquare className="h-12 w-12 mx-auto mb-4 text-muted-foreground" />
          <h2 className="text-lg font-semibold mb-2">请先登录</h2>
          <p className="text-sm text-muted-foreground">登录后即可管理待办事项</p>
        </div>
      </AppLayout>
    )
  }

  return (
    <AppLayout>
      <div className="p-6">
        {/* Header */}
        <div className="flex items-center justify-between mb-6">
          <div>
            <div className="flex items-center gap-2 mb-1">
              <CheckSquare className="h-5 w-5" />
              <h1 className="text-xl font-semibold">待办清单</h1>
            </div>
            <p className="text-sm text-muted-foreground">与规划自动同步</p>
          </div>
          <div className="flex items-center gap-2">
            <div className="relative">
              <button
                onClick={() => setShowFilter(!showFilter)}
                className="flex items-center gap-1.5 px-3 py-2 rounded-md border border-border hover:bg-muted transition-colors text-sm"
              >
                <Filter className="h-3.5 w-3.5" />
                <span>{filter === "all" ? "全部" : filter === "daily_recurring" ? "每日" : filter === "planning" ? "规划" : "手动"}</span>
              </button>
              {showFilter && (
                <div className="absolute right-0 top-full mt-1 w-28 p-1 rounded-lg border border-border bg-card shadow-lg z-10">
                  {(["all", "daily_recurring", "planning", "manual"] as const).map((f) => (
                    <button
                      key={f}
                      onClick={() => { setFilter(f); setShowFilter(false) }}
                      className={"w-full text-left px-3 py-1.5 rounded-md text-sm transition-colors " + (filter === f ? "bg-muted font-medium" : "hover:bg-muted")}
                    >
                      {f === "all" ? "全部" : f === "daily_recurring" ? "每日任务" : f === "planning" ? "规划同步" : "手动添加"}
                    </button>
                  ))}
                </div>
              )}
            </div>
            <button
              onClick={() => setShowNew(true)}
              className="flex items-center gap-2 px-4 py-2 rounded-md bg-primary text-primary-foreground hover:bg-primary/90 transition-colors text-sm"
            >
              <Plus className="h-4 w-4" />
              <span>新增任务</span>
            </button>
          </div>
        </div>

        {/* Progress */}
        <div className="mb-6 p-4 rounded-lg border border-border bg-card">
          <div className="flex items-center justify-between mb-2">
            <div className="flex items-center gap-2">
              <span className="text-sm font-medium">总进度</span>
              <span className={"text-xs px-1.5 py-0.5 rounded-full " + (progress === total && total > 0 ? "bg-green-500/10 text-green-600" : "bg-muted text-muted-foreground")}>
                {progress === total && total > 0 ? "全部完成" : "进行中"}
              </span>
            </div>
            <span className="text-sm text-muted-foreground">{progress}/{total}</span>
          </div>
          <div className="h-2 rounded-full bg-muted overflow-hidden">
            <div className="h-full bg-primary transition-all" style={{ width: total > 0 ? (progress / total) * 100 + "%" : "0%" }} />
          </div>
          <div className="flex items-center gap-4 mt-2 text-xs text-muted-foreground">
            <span>每日任务: {summary?.from_daily_recurring ?? 0} 项</span>
            <span>规划同步: {summary?.from_planning ?? 0} 项</span>
            <span>手动添加: {summary?.from_manual ?? 0} 项</span>
          </div>
        </div>

        {/* New Todo Modal */}
        {showNew && (
          <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/30" onClick={() => setShowNew(false)}>
            <div className="bg-card border border-border rounded-xl p-6 w-full max-w-md mx-4 shadow-xl" onClick={(e) => e.stopPropagation()}>
              <div className="flex items-center justify-between mb-4">
                <h3 className="font-semibold">新建任务</h3>
                <button onClick={() => setShowNew(false)} className="p-1 hover:bg-muted rounded">
                  <X className="h-4 w-4" />
                </button>
              </div>
              <input
                type="text"
                placeholder="任务名称"
                value={newTitle}
                onChange={(e) => setNewTitle(e.target.value)}
                className="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-3"
                autoFocus
                onKeyDown={(e) => e.key === "Enter" && handleCreate()}
              />
              <div className="flex gap-2 mb-3">
                {(["P0", "P1", "P2"] as const).map((p) => (
                  <button
                    key={p}
                    onClick={() => setNewPriority(p)}
                    className={`px-3 py-1.5 rounded-md text-sm border transition-colors ${
                      newPriority === p
                        ? "bg-primary text-primary-foreground border-primary"
                        : "border-border hover:bg-muted"
                    }`}
                  >
                    {p}
                  </button>
                ))}
              </div>
              <select
                value={newStage}
                onChange={(e) => setNewStage(e.target.value)}
                className="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-3"
              >
                <option value="">所属阶段（选填）</option>
                {stageOptions.map((s) => (
                  <option key={s} value={s}>{s}</option>
                ))}
              </select>
              {/* Fix 1: 日期选择器 */}
              <label className="text-xs text-muted-foreground block mb-1">截止日期</label>
              <input
                type="date"
                value={newDueDate}
                onChange={(e) => setNewDueDate(e.target.value)}
                className="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-4"
              />
              <div className="flex gap-2">
                <button onClick={handleCreate} className="flex-1 px-4 py-2.5 rounded-lg bg-primary text-primary-foreground hover:bg-primary/90 transition-colors text-sm font-medium">
                  创建
                </button>
                <button onClick={() => setShowNew(false)} className="px-4 py-2.5 rounded-lg border border-border hover:bg-muted transition-colors text-sm">
                  取消
                </button>
              </div>
            </div>
          </div>
        )}

        {/* Todo List */}
        <div className="space-y-2">
          {loading ? (
            <div className="text-center py-12">
              <LoaderCircle className="h-6 w-6 mx-auto animate-spin text-muted-foreground" />
            </div>
          ) : filteredTodos.length === 0 ? (
            <div className="text-center py-12 text-muted-foreground">
              <CheckSquare className="h-8 w-8 mx-auto mb-2 opacity-50" />
              <p className="text-sm">暂无待办任务</p>
              <button
                onClick={() => setShowNew(true)}
                className="mt-3 text-sm text-primary hover:underline"
              >
                + 新建一个
              </button>
            </div>
          ) : (
            filteredTodos.map((todo) => (
              <div
                key={todo.todo_id}
                className="flex items-center gap-3 p-4 rounded-lg border border-border bg-card hover:bg-muted/50 transition-colors group"
              >
                <button
                  onClick={() => handleToggle(todo)}
                  className={"p-1 rounded flex-shrink-0 transition-colors " + (todo.status === "completed" ? "bg-primary text-primary-foreground" : todo.source === "daily_recurring" ? "bg-blue-500/20 hover:bg-blue-500/30" : "bg-muted hover:bg-primary/20")}
                >
                  {todo.status === "completed" ? <CheckSquare className="h-4 w-4" /> : <Circle className="h-4 w-4" />}
                </button>
                <div className="flex-1 min-w-0">
                  <p className={"text-sm " + (todo.status === "completed" ? "text-muted-foreground line-through" : "")}>
                    {todo.title}
                  </p>
                  <div className="flex items-center gap-2 mt-1">
                    {(todo as any).estimated_minutes && (
                      <span className="text-[10px] text-muted-foreground/60">
                        {(todo as any).estimated_minutes}min
                      </span>
                    )}
                    <span className={"text-[10px] px-1.5 py-0.5 rounded-full " + priorityColors[todo.priority]}>
                      {todo.priority}
                    </span>
                    {todo.stage && (
                      <span className="text-[10px] text-muted-foreground flex items-center gap-1">
                        <Kanban className="h-2.5 w-2.5" />
                        {todo.stage}
                      </span>
                    )}
                    <span className={"text-[10px] " + (
                      todo.source === "daily_recurring" ? "text-blue-500" : todo.source === "planning" ? "text-primary" : "text-muted-foreground"
                    )}>
                      {todo.source === "daily_recurring" ? "📋 每日" : todo.source === "planning" ? "规划同步" : "手动"}
                    </span>
                  </div>
                  {/* 进度条：番茄钟实际时间 / 计划时间 */}
                  {(todo as any).estimated_minutes && (
                    <div className="flex items-center gap-2 mt-1">
                      <div className="flex-1 h-1.5 rounded-full bg-muted overflow-hidden">
                        <div
                          className="h-full rounded-full bg-primary transition-all"
                          style={{
                            width: Math.min(100, ((pomodoroMinutes[(todo as any).plan_task_id || ""] || 0) / (todo as any).estimated_minutes) * 100) + "%"
                          }}
                        />
                      </div>
                      <span className="text-[10px] text-muted-foreground/60 flex-shrink-0">
                        <Clock className="h-2.5 w-2.5 inline mr-0.5" />
                        {pomodoroMinutes[(todo as any).plan_task_id || ""] || 0}/{((todo as any).estimated_minutes)}min
                      </span>
                    </div>
                  )}
                </div>
                <button
                  onClick={() => {
                    if (todo.source === "daily_recurring") {
                      if (confirm('确定忽略今天的该任务？再次点击可恢复。')) handleDelete(todo.todo_id)
                    } else {
                      if (confirm('确定删除此任务？')) handleDelete(todo.todo_id)
                    }
                  }}
                  className="p-1.5 rounded-md opacity-0 group-hover:opacity-100 hover:bg-red-500/10 text-red-500 transition-all"
                  title={todo.source === "daily_recurring" ? "忽略当天" : "删除"}
                >
                  <X className="h-3.5 w-3.5" />
                </button>
              </div>
            ))
          )}
        </div>
      </div>
    </AppLayout>
  )
}
