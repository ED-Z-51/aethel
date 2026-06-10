"use client"

import { useEffect, useState } from "react"
import { AppLayout } from "@/components/app-layout"
import { Calendar, ChevronLeft, ChevronRight, Layers, CheckCircle, Circle, LoaderCircle } from "lucide-react"
import { calendarApi } from "@/lib/api"
import type { ApiCalendarData, ApiDailyTaskItem } from "@/lib/types"

export default function CalendarPage() {
  const [viewMode, setViewMode] = useState<"default" | "phases">("default")
  const [data, setData] = useState<ApiCalendarData | null>(null)
  const [loading, setLoading] = useState(true)
  const [currentMonth, setCurrentMonth] = useState(() => new Date())
  const todayStr = new Date().toISOString().substring(0, 10)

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
    if (!targetPhase) return true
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
      // 重新加载数据，并刷新当前选中日的任务列表
      const res = await calendarApi.getPhases()
      if (res.data) {
        setData(res.data)
        if (selectedDay) {
          const refreshedDay = (res.data.daily_tasks || []).find(t => t.date === selectedDay)
          if (refreshedDay) setDayTodos(refreshedDay.items || [])
        }
      }
    } catch { /* 静默 */ }
    setTogglingIds(prev => { const next = new Set(prev); next.delete(planTaskId); return next })
  }

  const handleDayClick = (dateStr: string) => {
    const found = getDayData(dateStr)
    if (found && found.items && found.items.length > 0) {
      setSelectedDay(dateStr === selectedDay ? null : dateStr)
      setDayTodos(found.items)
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

  // 格式化日期为 YYYY-MM-DD
  const fmtDate = (d: number) =>
    `${year}-${String(month + 1).padStart(2, "0")}-${String(d).padStart(2, "0")}`

  // isCurrentMonth 当前未使用，留作后续"回到今天"按钮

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
            <p className="text-sm text-muted-foreground">时间块视图，关键节点高亮</p>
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

        {/* Month Header — 动态月份 */}
        <div className="flex items-center justify-between mb-4">
          <button onClick={prevMonth} className="p-1.5 rounded-md hover:bg-muted transition-colors">
            <ChevronLeft className="h-4 w-4" />
          </button>
          <h2 className="font-semibold">{monthLabel}</h2>
          <button onClick={nextMonth} className="p-1.5 rounded-md hover:bg-muted transition-colors">
            <ChevronRight className="h-4 w-4" />
          </button>
        </div>

        {/* Phase Bar (visible in phase mode) */}
        {viewMode === "phases" && (
          <div className="mb-4 p-3 rounded-lg border border-border bg-card">
            <div className="flex items-center gap-2 mb-2">
              <Layers className="h-3.5 w-3.5 text-muted-foreground" />
              <span className="text-xs text-muted-foreground">阶段覆盖</span>
            </div>
            <div className="flex h-6 rounded-md overflow-hidden">
              {phases.map((phase, i) => (
                <div
                  key={i}
                  className="flex items-center justify-center text-[10px] text-white font-medium"
                  style={{ flex: 1 }}
                >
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

                // 颜色优先级 — 高亮里程碑(红) > 考试日(橙) > 阶段过渡(蓝) > 默认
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
                    className={"aspect-square rounded-lg flex flex-col items-center justify-start pt-1 text-sm transition-colors relative cursor-pointer overflow-hidden " + dayStyle}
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
                  </div>
                )
              })}
            </div>
          </div>
        )}

        {/* Daily TODO List（v2.2: 显示来源标记） */}
        {selectedDay && dayTodos.length > 0 && (
          <div className="mt-4 p-4 rounded-lg border border-border bg-card">
            <div className="flex items-center gap-2 mb-3">
              <CheckCircle className="h-4 w-4 text-primary" />
              <h3 className="font-medium text-sm">{selectedDay} 待办</h3>
              <span className="text-xs text-muted-foreground ml-auto">
                {dayTodos.filter(t => t.completed).length}/{dayTodos.length} 完成
              </span>
            </div>
            <div className="space-y-1.5">
              {dayTodos.map((todo, ti) => (
                <div key={todo.todo_id || todo.plan_task_id || ti} className="flex items-center gap-2.5 px-3 py-2 rounded-md hover:bg-muted/50 transition-colors">
                  <button
                    onClick={(e) => {
                      e.stopPropagation()
                      const planTaskId = (todo as any).plan_task_id
                      if (planTaskId) handleToggleCompletion(planTaskId, todo.completed)
                    }}
                    disabled={togglingIds.has((todo as any).plan_task_id || "")}
                    className={"p-1 rounded flex-shrink-0 transition-colors cursor-pointer " + (todo.completed ? "bg-primary text-primary-foreground" : "hover:bg-muted")}
                    title={todo.completed ? "标记未完成" : "标记完成"}
                  >
                    {togglingIds.has((todo as any).plan_task_id || "")
                      ? <LoaderCircle className="h-3.5 w-3.5 animate-spin" />
                      : todo.completed
                        ? <CheckCircle className="h-3.5 w-3.5 text-green-500 flex-shrink-0" />
                        : <Circle className="h-3.5 w-3.5 text-blue-400 flex-shrink-0" />
                    }
                  </button>
                  <span className={`text-sm flex-1 ${todo.completed ? "text-muted-foreground line-through" : ""}`}>
                    {todo.title}
                  </span>
                  {/* 预计时长 */}
                  {(todo as any).estimated_minutes && (
                    <span className="text-[10px] text-muted-foreground/60 flex-shrink-0 w-12 text-right">
                      {(todo as any).estimated_minutes}min
                    </span>
                  )}
                  {/* v2.2: 来源标签 */}
                  {(todo as any).source === "daily_recurring" && (
                    <span className="text-[10px] text-blue-500 bg-blue-500/10 px-1.5 py-0.5 rounded-full flex-shrink-0">每日</span>
                  )}
                  {(todo as any).source === "planning" && (
                    <span className="text-[10px] text-green-500 bg-green-500/10 px-1.5 py-0.5 rounded-full flex-shrink-0">规划</span>
                  )}
                  {(todo as any).phase_name && (
                    <span className="text-[10px] text-muted-foreground bg-muted px-1.5 py-0.5 rounded-full flex-shrink-0 max-w-[80px] truncate">
                      {(todo as any).phase_name}
                    </span>
                  )}
                </div>
              ))}
            </div>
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

        {/* 关键节点列表（v2.2: 支持 highlighted 高亮标记） */}
        {data?.milestones && data.milestones.length > 0 && (
          <div className="mt-4 p-4 rounded-lg border border-border bg-card">
            <div className="flex items-center gap-2 mb-3">
              <Calendar className="h-4 w-4 text-primary" />
              <h3 className="font-medium text-sm">关键节点</h3>
              <span className="text-xs text-muted-foreground ml-auto">{data.milestones.length} 个节点</span>
            </div>
            <div className="space-y-1.5 max-h-48 overflow-y-auto">
              {data.milestones.map((m, i) => {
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
      </div>
    </AppLayout>
  )
}
