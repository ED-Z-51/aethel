"use client"

import { useEffect, useState } from "react"
import { AppLayout } from "@/components/app-layout"
import {
  Calendar, ChevronLeft, ChevronRight, Layers, CheckCircle, Circle, LoaderCircle,
  Plus, Pencil, Trash2, X
} from "lucide-react"
import { calendarApi, todoApi } from "@/lib/api"
import type { ApiCalendarData, ApiDailyTaskItem } from "@/lib/types"

export default function CalendarPage() {
  const [viewMode, setViewMode] = useState<"default" | "phases">("default")
  const [data, setData] = useState<ApiCalendarData | null>(null)
  const [loading, setLoading] = useState(true)
  const [currentMonth, setCurrentMonth] = useState(() => new Date())
  const todayStr = new Date().toISOString().substring(0, 10)

  // Fix 4: 创建/编辑弹窗状态
  const [creatingDate, setCreatingDate] = useState<string | null>(null)
  const [newTodoTitle, setNewTodoTitle] = useState("")
  const [editingTodo, setEditingTodo] = useState<{ id: string; title: string; date: string } | null>(null)
  const [editTodoTitle, setEditTodoTitle] = useState("")

  useEffect(() => { loadData() }, [])

  const loadData = async () => {
    setLoading(true)
    try {
      const res = await calendarApi.getPhases()
      if (res.data) setData(res.data)
    } catch { /* keep null */
    } finally { setLoading(false) }
  }

  const phases = data?.phases ?? []
  const allMilestones = data?.milestones ?? []
  const dailyTasks = data?.daily_tasks ?? []

  const [selectedDay, setSelectedDay] = useState<string | null>(null)
  const [dayTodos, setDayTodos] = useState<ApiDailyTaskItem[]>([])
  const [togglingIds, setTogglingIds] = useState<Set<string>>(new Set())

  // 当前活跃阶段（完整日期比较）
  const currentPhase = phases.find((p) => {
    if (!p.start_date || !p.end_date) return false
    return todayStr >= p.start_date && todayStr <= p.end_date
  })

  // 里程碑：只显示当前阶段日期范围内的（按日期判断归属阶段）
  const currentMilestones = allMilestones.filter(m => {
    if (!m.date) return false
    const md = String(m.date).substring(0, 10)
    const targetPhase = selectedDay
      ? phases.find(p => md >= String(p.start_date).substring(0, 10) && md <= String(p.end_date).substring(0, 10))
      : currentPhase
    // Bug 2: 找不到归属阶段时不显示
    if (!targetPhase) return false
    const sd = String(targetPhase.start_date).substring(0, 10)
    const ed = String(targetPhase.end_date).substring(0, 10)
    return md >= sd && md <= ed
  })
  const highlightedMilestones = currentMilestones.filter(m => m.highlighted)
  const highlightedDateSet = new Set(highlightedMilestones.map(m => m.date))
  const examDateSet = new Set(allMilestones.filter(m => m.type === "exam").map(m => m.date))
  const transitionDateSet = new Set(allMilestones.filter(m => m.type === "transition").map(m => m.date))

  const getDayData = (dateStr: string) => dailyTasks.find(t => t.date === dateStr)

  const getTaskStatus = (dateStr: string) => {
    const found = getDayData(dateStr)
    if (!found || found.total === 0) return "none"
    if (found.completed >= found.total) return "done"
    return "partial"
  }

  /** 勾选/取消 daily_recurring 任务 */
  const handleToggleCompletion = async (planTaskId: string, currentCompleted: boolean) => {
    setTogglingIds(prev => new Set([...prev, planTaskId]))
    try {
      await calendarApi.toggleCompletion(planTaskId, !currentCompleted, selectedDay || undefined)
      const res = await calendarApi.getPhases()
      if (res.data) {
        setData(res.data)
        refreshDayTodos(res.data)
      }
    } catch { /* 静默 */ }
    setTogglingIds(prev => { const next = new Set(prev); next.delete(planTaskId); return next })
  }

  /** Fix 4: 刷新已选中日的任务列表 */
  const refreshDayTodos = (newData: ApiCalendarData) => {
    if (selectedDay) {
      const refreshedDay = (newData.daily_tasks || []).find(t => t.date === selectedDay)
      if (refreshedDay) setDayTodos(refreshedDay.items || [])
    }
  }

  const handleDayClick = (dateStr: string) => {
    const found = getDayData(dateStr)
    if (found && found.items && found.items.length > 0) {
      setSelectedDay(dateStr === selectedDay ? null : dateStr)
      setDayTodos(found.items)
    } else {
      // 当天无任务时，点击直接弹出创建
      setSelectedDay(dateStr === selectedDay ? null : dateStr)
      setDayTodos([])
    }
  }

  // 月份导航
  const year = currentMonth.getFullYear()
  const month = currentMonth.getMonth() // 0-indexed
  const monthLabel = `${year}年${month + 1}月`
  const daysInMonth = new Date(year, month + 1, 0).getDate()
  const firstDayOfWeek = new Date(year, month, 1).getDay()
  const todayDate = new Date()

  const prevMonth = () => setCurrentMonth(new Date(year, month - 1, 1))
  const nextMonth = () => setCurrentMonth(new Date(year, month + 1, 1))

  const fmtDate = (d: number) =>
    `${year}-${String(month + 1).padStart(2, "0")}-${String(d).padStart(2, "0")}`

  // ========== Fix 4: 增删改操作 ==========

  /** 创建新任务 */
  const handleCreateTodo = async () => {
    if (!creatingDate || !newTodoTitle.trim()) return
    try {
      await todoApi.create({ title: newTodoTitle.trim(), due_date: creatingDate })
      setCreatingDate(null)
      setNewTodoTitle("")
      const res = await calendarApi.getPhases()
      if (res.data) { setData(res.data); refreshDayTodos(res.data) }
    } catch { /* 静默 */ }
  }

  /** 编辑任务 */
  const handleEditTodo = async () => {
    if (!editingTodo || !editTodoTitle.trim()) return
    try {
      await todoApi.update(editingTodo.id, { title: editTodoTitle.trim() })
      setEditingTodo(null)
      setEditTodoTitle("")
      const res = await calendarApi.getPhases()
      if (res.data) { setData(res.data); refreshDayTodos(res.data) }
    } catch { /* 静默 */ }
  }

  /** 删除任务 */
  const handleDeleteTodo = async (todoId: string) => {
    try {
      await todoApi.delete(todoId)
      const res = await calendarApi.getPhases()
      if (res.data) { setData(res.data); refreshDayTodos(res.data) }
    } catch { /* 静默 */ }
  }

  return (
    <AppLayout>
      <div className="p-6">
        {/* Header */}
        <div className="flex items-center justify-between mb-6">
          <div>
            <div className="flex items-center gap-2 mb-1">
              <Calendar className="h-5 w-5" />
              <h1 className="text-xl font-semibold">日历</h1>
            </div>
            <p className="text-sm text-muted-foreground">点击日期查看任务，悬停显示 [+] 添加</p>
          </div>
          <div className="flex items-center gap-2">
            <button
              onClick={() => setViewMode(viewMode === "default" ? "phases" : "default")}
              className={"flex items-center gap-1.5 px-3 py-1.5 rounded-md text-sm transition-colors " +
                (viewMode === "phases" ? "bg-primary text-primary-foreground" : "border border-border hover:bg-muted")
              }
            >
              <Layers className="h-3.5 w-3.5" />
              <span>阶段概览</span>
            </button>
          </div>
        </div>

        {/* Month Header */}
        <div className="flex items-center justify-between mb-4">
          <button onClick={prevMonth} className="p-1.5 rounded-md hover:bg-muted transition-colors">
            <ChevronLeft className="h-4 w-4" />
          </button>
          <h2 className="font-semibold">{monthLabel}</h2>
          <button onClick={nextMonth} className="p-1.5 rounded-md hover:bg-muted transition-colors">
            <ChevronRight className="h-4 w-4" />
          </button>
        </div>

        {/* Phase Bar */}
        {viewMode === "phases" && (
          <div className="mb-4 p-3 rounded-lg border border-border bg-card">
            <div className="flex items-center gap-2 mb-2">
              <Layers className="h-3.5 w-3.5 text-muted-foreground" />
              <span className="text-xs text-muted-foreground">阶段覆盖</span>
            </div>
            <div className="flex h-6 rounded-md overflow-hidden">
              {phases.map((phase, i) => (
                <div key={i} className="flex items-center justify-center text-[10px] text-white font-medium" style={{ flex: 1 }}>
                  {phase.name.slice(0, 4)}
                </div>
              ))}
            </div>
          </div>
        )}

        {loading ? (
          <div className="p-4 rounded-lg border border-border bg-card flex items-center justify-center py-20 text-muted-foreground">
            <LoaderCircle className="h-6 w-6 animate-spin mr-2" />
            <span className="text-sm">加载中...</span>
          </div>
        ) : (
          <div className="p-4 rounded-lg border border-border bg-card">
            <div className="grid grid-cols-7 gap-1 mb-2">
              {["日", "一", "二", "三", "四", "五", "六"].map((day) => (
                <div key={day} className="text-center text-xs text-muted-foreground py-2">{day}</div>
              ))}
            </div>
            <div className="grid grid-cols-7 gap-1">
              {Array.from({ length: firstDayOfWeek }).map((_, i) => (
                <div key={"empty-" + i} className="aspect-square" />
              ))}
              {Array.from({ length: daysInMonth }, (_, i) => i + 1).map((day) => {
                const dateStr = fmtDate(day)
                const isToday = dateStr === todayStr
                const taskStatus = getTaskStatus(dateStr)
                const isHighlighted = highlightedDateSet.has(dateStr)
                const isExamDay = examDateSet.has(dateStr)
                const isTransitionDay = transitionDateSet.has(dateStr)
                const dayMilestone = highlightedMilestones.find(m => m.date === dateStr)
                const isSelected = selectedDay === dateStr

                const dayStyle = isToday ? "bg-primary text-primary-foreground font-semibold" :
                  isHighlighted ? "bg-red-50 dark:bg-red-950/20 text-red-700 dark:text-red-300 ring-1 ring-red-300 dark:ring-red-700" :
                  isExamDay ? "bg-orange-500/10 text-orange-600 border border-orange-500/20" :
                  isTransitionDay ? "bg-blue-500/10 text-blue-600 border border-blue-500/20" :
                  isSelected ? "ring-2 ring-primary bg-muted" :
                  "hover:bg-muted"

                return (
                  <div
                    key={dateStr}
                    onClick={() => handleDayClick(dateStr)}
                    className={"aspect-square rounded-lg flex flex-col items-center justify-start pt-1 text-sm transition-colors relative cursor-pointer overflow-hidden group " + dayStyle}
                  >
                    <span>{day}</span>
                    {isHighlighted && dayMilestone && (
                      <span className="text-[9px] leading-tight text-red-600 dark:text-red-300 font-medium truncate max-w-full px-0.5 mt-0.5">
                        📌{dayMilestone.title.substring(0, 6)}
                      </span>
                    )}
                    {taskStatus === "done" && !isHighlighted && <span className="absolute top-0.5 right-0.5"><CheckCircle className="h-2.5 w-2.5 text-green-500" /></span>}
                    {taskStatus === "partial" && <span className="absolute top-0.5 right-0.5"><Circle className="h-2.5 w-2.5 text-muted-foreground" /></span>}
                    {isExamDay && !isHighlighted && <span className="absolute bottom-0.5 left-1/2 -translate-x-1/2 w-1 h-1 rounded-full bg-orange-500" />}
                    {isTransitionDay && !isHighlighted && <span className="absolute bottom-0.5 left-1/2 -translate-x-1/2 w-1 h-1 rounded-full bg-blue-500" />}
                    {/* Fix 4: "➕" 按钮 — 悬停显示 */}
                    <button
                      onClick={(e) => { e.stopPropagation(); setCreatingDate(dateStr); setNewTodoTitle("") }}
                      className="absolute bottom-0.5 right-0.5 opacity-0 group-hover:opacity-100 transition-opacity w-4 h-4 rounded-full bg-primary/20 hover:bg-primary/40 flex items-center justify-center"
                      title="添加任务"
                    >
                      <Plus className="h-2.5 w-2.5" />
                    </button>
                  </div>
                )
              })}
            </div>
          </div>
        )}

        {/* Daily TODO List — Fix 4: 增加编辑/删除按钮 */}
        {selectedDay && (
          <div className="mt-4 p-4 rounded-lg border border-border bg-card">
            <div className="flex items-center gap-2 mb-3">
              <CheckCircle className="h-4 w-4 text-primary" />
              <h3 className="font-medium text-sm">{selectedDay} 待办</h3>
              <button
                onClick={() => { setCreatingDate(selectedDay); setNewTodoTitle("") }}
                className="ml-2 flex items-center gap-1 text-xs text-primary hover:underline"
              >
                <Plus className="h-3 w-3" /> 添加
              </button>
              <span className="text-xs text-muted-foreground ml-auto">
                {dayTodos.filter(t => t.completed).length}/{dayTodos.length} 完成
              </span>
            </div>
            {dayTodos.length === 0 ? (
              <p className="text-xs text-muted-foreground text-center py-4">当天暂无任务，点击上方「添加」创建</p>
            ) : (
              <div className="space-y-1.5">
                {dayTodos.map((todo, ti) => {
                  const isDailyRecurring = todo.source === "daily_recurring"
                  return (
                    <div key={todo.id || ti} className="flex items-center gap-2.5 px-3 py-2 rounded-md hover:bg-muted/50 transition-colors group/item">
                      <button
                        onClick={(e) => {
                          e.stopPropagation()
                          const planTaskId = todo.plan_task_id
                          if (planTaskId) handleToggleCompletion(planTaskId, todo.completed)
                        }}
                        disabled={togglingIds.has(todo.plan_task_id || "")}
                        className={"p-1 rounded flex-shrink-0 transition-colors cursor-pointer " + (todo.completed ? "bg-primary text-primary-foreground" : "hover:bg-muted")}
                        title={todo.completed ? "标记未完成" : "标记完成"}
                      >
                        {togglingIds.has(todo.plan_task_id || "")
                          ? <LoaderCircle className="h-3.5 w-3.5 animate-spin" />
                          : todo.completed
                            ? <CheckCircle className="h-3.5 w-3.5 text-green-500 flex-shrink-0" />
                            : <Circle className="h-3.5 w-3.5 text-blue-400 flex-shrink-0" />
                        }
                      </button>
                      <span className={`text-sm flex-1 ${todo.completed ? "text-muted-foreground line-through" : ""}`}>
                        {todo.title}
                      </span>
                      {todo.estimated_minutes != null && (
                        <span className="text-[10px] text-muted-foreground/60 flex-shrink-0 w-12 text-right">
                          {todo.estimated_minutes}min
                        </span>
                      )}
                      {todo.source === "daily_recurring" && (
                        <span className="text-[10px] text-blue-500 bg-blue-500/10 px-1.5 py-0.5 rounded-full flex-shrink-0">每日</span>
                      )}
                      {todo.source === "weekly" && (
                        <span className="text-[10px] text-purple-500 bg-purple-500/10 px-1.5 py-0.5 rounded-full flex-shrink-0">周期</span>
                      )}
                      {todo.source === "manual" && (
                        <span className="text-[10px] text-green-500 bg-green-500/10 px-1.5 py-0.5 rounded-full flex-shrink-0">手动</span>
                      )}
                      {todo.phase_name && (
                        <span className="text-[10px] text-muted-foreground bg-muted px-1.5 py-0.5 rounded-full flex-shrink-0 max-w-[80px] truncate">
                          {todo.phase_name}
                        </span>
                      )}
                      {/* Fix 4: 手动任务可编辑/删除 */}
                      {!isDailyRecurring && (
                        <div className="flex items-center gap-0.5 opacity-0 group-hover/item:opacity-100 transition-opacity">
                          <button
                            onClick={(e) => { e.stopPropagation(); setEditingTodo({ id: todo.id, title: todo.title, date: selectedDay }); setEditTodoTitle(todo.title) }}
                            className="p-1 rounded hover:bg-muted transition-colors"
                            title="编辑"
                          >
                            <Pencil className="h-3 w-3 text-muted-foreground" />
                          </button>
                          <button
                            onClick={(e) => { e.stopPropagation(); if (confirm(`删除「${todo.title}」？`)) handleDeleteTodo(todo.id) }}
                            className="p-1 rounded hover:bg-red-50 dark:hover:bg-red-950/20 transition-colors"
                            title="删除"
                          >
                            <Trash2 className="h-3 w-3 text-red-400" />
                          </button>
                        </div>
                      )}
                    </div>
                  )
                })}
              </div>
            )}
          </div>
        )}

        {/* Current Phase Info */}
        {currentPhase && (
          <div className="mt-4 p-4 rounded-lg border border-border bg-card">
            <div className="flex items-center gap-2 mb-2">
              <Layers className="h-4 w-4 text-primary" />
              <h3 className="font-medium text-sm">当前阶段</h3>
            </div>
            <div className="flex items-center gap-3">
              <div className="w-2 h-8 rounded-full bg-blue-500" />
              <div>
                <p className="text-sm font-medium">{currentPhase.name}</p>
                <p className="text-xs text-muted-foreground">
                  {currentPhase.start_date} ~ {currentPhase.end_date}
                </p>
              </div>
              <div className="ml-auto text-right">
                <div className="text-sm font-bold">{Math.round((currentPhase.progress ?? 0) * 100)}%</div>
                <p className="text-xs text-muted-foreground">进度</p>
              </div>
            </div>
          </div>
        )}

        {/* 关键节点列表（Bug 2: 只显示当前阶段） */}
        {currentMilestones.length > 0 && (
          <div className="mt-4 p-4 rounded-lg border border-border bg-card">
            <div className="flex items-center gap-2 mb-3">
              <Calendar className="h-4 w-4 text-primary" />
              <h3 className="font-medium text-sm">关键节点</h3>
              <span className="text-xs text-muted-foreground ml-auto">{currentMilestones.length} 个节点</span>
            </div>
            <div className="space-y-1.5 max-h-48 overflow-y-auto">
              {currentMilestones.map((m, i) => {
                const type = (m as any).type || "plan"
                const isHighlighted = (m as any).highlighted
                const colorMap: Record<string, string> = {
                  exam: "bg-orange-500/10 text-orange-600 border-orange-500/20",
                  transition: "bg-blue-500/10 text-blue-600 border-blue-500/20",
                  plan: "bg-yellow-500/10 text-yellow-600 border-yellow-500/20",
                }
                return (
                  <div key={i} className={`flex items-start gap-2.5 px-3 py-2 rounded-md border ${
                    isHighlighted
                      ? "bg-red-50 dark:bg-red-950/20 text-red-700 dark:text-red-300 border-red-300 dark:border-red-700 ring-1 ring-red-300"
                      : colorMap[type] || colorMap.plan
                  }`}>
                    <span className="mt-0.5 text-sm">{isHighlighted ? "📌" : type === "exam" ? "📋" : type === "transition" ? "🔄" : "📍"}</span>
                    <div className="min-w-0 flex-1">
                      <p className={`text-sm font-medium truncate ${isHighlighted ? "text-red-700 dark:text-red-300" : ""}`}>{m.title}</p>
                      <p className="text-xs opacity-70">{m.date} — {m.description}</p>
                    </div>
                    {isHighlighted && <span className="text-[10px] text-red-500 bg-red-500/10 px-1.5 py-0.5 rounded-full flex-shrink-0">重要</span>}
                  </div>
                )
              })}
            </div>
          </div>
        )}

        {/* Legend */}
        <div className="mt-4 p-4 rounded-lg border border-border bg-card">
          <h3 className="text-sm font-medium mb-3">图例</h3>
          <div className="grid grid-cols-2 gap-2">
            <div className="flex items-center gap-2"><div className="w-4 h-4 rounded bg-primary" /><span className="text-sm text-muted-foreground">今天</span></div>
            <div className="flex items-center gap-2"><div className="w-3 h-3 rounded bg-red-100 dark:bg-red-950/30 ring-1 ring-red-300" /><span className="text-sm text-muted-foreground">重要节点（高亮）</span></div>
            <div className="flex items-center gap-2"><div className="w-2 h-2 rounded-full bg-orange-500" /><span className="text-sm text-muted-foreground">考试节点</span></div>
            <div className="flex items-center gap-2"><div className="w-2 h-2 rounded-full bg-blue-500" /><span className="text-sm text-muted-foreground">阶段过渡</span></div>
            <div className="flex items-center gap-2"><CheckCircle className="h-4 w-4 text-green-500" /><span className="text-sm text-muted-foreground">任务完成</span></div>
            <div className="flex items-center gap-2"><Circle className="h-4 w-4 text-muted-foreground" /><span className="text-sm text-muted-foreground">有待办任务</span></div>
          </div>
        </div>

        {/* ========== Fix 4: 创建任务弹窗 ========== */}
        {creatingDate && (
          <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40" onClick={() => setCreatingDate(null)}>
            <div className="bg-card rounded-xl p-5 w-80 shadow-xl border border-border" onClick={e => e.stopPropagation()}>
              <div className="flex items-center justify-between mb-3">
                <h4 className="font-medium text-sm">添加任务 — {creatingDate}</h4>
                <button onClick={() => setCreatingDate(null)} className="p-1 rounded hover:bg-muted"><X className="h-4 w-4" /></button>
              </div>
              <input
                autoFocus
                value={newTodoTitle}
                onChange={e => setNewTodoTitle(e.target.value)}
                onKeyDown={e => { if (e.key === "Enter") handleCreateTodo() }}
                placeholder="输入任务名称..."
                className="w-full px-3 py-2 rounded-md border border-border bg-background text-sm outline-none focus:ring-2 focus:ring-primary/30 mb-3"
              />
              <div className="flex justify-end gap-2">
                <button onClick={() => setCreatingDate(null)} className="px-3 py-1.5 text-xs rounded-md border border-border hover:bg-muted">取消</button>
                <button onClick={handleCreateTodo} disabled={!newTodoTitle.trim()} className="px-3 py-1.5 text-xs rounded-md bg-primary text-primary-foreground hover:opacity-90 disabled:opacity-40">添加</button>
              </div>
            </div>
          </div>
        )}

        {/* ========== Fix 4: 编辑任务弹窗 ========== */}
        {editingTodo && (
          <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40" onClick={() => setEditingTodo(null)}>
            <div className="bg-card rounded-xl p-5 w-80 shadow-xl border border-border" onClick={e => e.stopPropagation()}>
              <div className="flex items-center justify-between mb-3">
                <h4 className="font-medium text-sm">编辑任务</h4>
                <button onClick={() => setEditingTodo(null)} className="p-1 rounded hover:bg-muted"><X className="h-4 w-4" /></button>
              </div>
              <input
                autoFocus
                value={editTodoTitle}
                onChange={e => setEditTodoTitle(e.target.value)}
                onKeyDown={e => { if (e.key === "Enter") handleEditTodo() }}
                placeholder="任务名称"
                className="w-full px-3 py-2 rounded-md border border-border bg-background text-sm outline-none focus:ring-2 focus:ring-primary/30 mb-3"
              />
              <div className="flex justify-between">
                <button
                  onClick={() => { if (confirm(`删除「${editingTodo.title}」？`)) { handleDeleteTodo(editingTodo.id); setEditingTodo(null) } }}
                  className="px-3 py-1.5 text-xs rounded-md text-red-500 hover:bg-red-50 dark:hover:bg-red-950/20"
                >
                  删除
                </button>
                <div className="flex gap-2">
                  <button onClick={() => setEditingTodo(null)} className="px-3 py-1.5 text-xs rounded-md border border-border hover:bg-muted">取消</button>
                  <button onClick={handleEditTodo} disabled={!editTodoTitle.trim()} className="px-3 py-1.5 text-xs rounded-md bg-primary text-primary-foreground hover:opacity-90 disabled:opacity-40">保存</button>
                </div>
              </div>
            </div>
          </div>
        )}
      </div>
    </AppLayout>
  )
}
