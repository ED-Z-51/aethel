"use client"

import { useEffect, useState } from "react"
import { AppLayout } from "@/components/app-layout"
import { Calendar, ChevronLeft, ChevronRight, Layers, CheckCircle, Circle, Loader2 } from "lucide-react"
import { calendarApi } from "@/lib/api"
import type { ApiCalendarData } from "@/lib/types"

export default function CalendarPage() {
  const [viewMode, setViewMode] = useState<"default" | "phases">("default")
  const [data, setData] = useState<ApiCalendarData | null>(null)
  const [loading, setLoading] = useState(true)
  const today = new Date()
  const [currentMonth, setCurrentMonth] = useState(today.getMonth())
  const [currentYear, setCurrentYear] = useState(today.getFullYear())

  const daysInMonth = new Date(currentYear, currentMonth + 1, 0).getDate()
  const firstDayOfWeek = new Date(currentYear, currentMonth, 1).getDay()

  useEffect(() => {
    loadData()
  }, [])

  const loadData = async () => {
    setLoading(true)
    try {
      const res = await calendarApi.getPhases()
      if (res.data) setData(res.data)
    } catch {
      // keep null
    } finally {
      setLoading(false)
    }
  }

  const phases = data?.phases ?? []
  const milestones = (data?.milestones ?? [])
  const dailyTasks = data?.daily_tasks ?? []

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

        {/* Month Header */}
        <div className="flex items-center justify-between mb-4">
          <button
            onClick={() => {
              if (currentMonth === 0) {
                setCurrentMonth(11)
                setCurrentYear(currentYear - 1)
              } else {
                setCurrentMonth(currentMonth - 1)
              }
            }}
            className="p-1.5 rounded-md hover:bg-muted transition-colors"
          >
            <ChevronLeft className="h-4 w-4" />
          </button>
          <h2 className="font-semibold">{currentYear}年{currentMonth + 1}月</h2>
          <button
            onClick={() => {
              if (currentMonth === 11) {
                setCurrentMonth(0)
                setCurrentYear(currentYear + 1)
              } else {
                setCurrentMonth(currentMonth + 1)
              }
            }}
            className="p-1.5 rounded-md hover:bg-muted transition-colors"
          >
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
            <Loader2 className="h-6 w-6 animate-spin mr-2" />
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
              {Array.from({ length: firstDayOfWeek }, (_, i) => (
                <div key={"empty-" + i} className="aspect-square" />
              ))}
              {Array.from({ length: daysInMonth }, (_, i) => i + 1).map((day) => {
                const dateStr = `${currentYear}-${String(currentMonth + 1).padStart(2, "0")}-${String(day).padStart(2, "0")}`
                const isToday = day === today.getDate() && currentMonth === today.getMonth() && currentYear === today.getFullYear()
                const isMilestone = (data?.milestones ?? []).some(m => m.date === dateStr)
                const found = dailyTasks.find(t => t.date === dateStr)
                const taskStatus = !found || found.total === 0 ? "none" : found.completed >= found.total ? "done" : "partial"

                return (
                  <div
                    key={day}
                    className={"aspect-square rounded-lg flex flex-col items-center justify-center text-sm transition-colors relative " + (
                      isToday ? "bg-primary text-primary-foreground font-semibold" :
                      isMilestone ? "bg-yellow-500/10 text-yellow-600 border border-yellow-500/20" :
                      "hover:bg-muted"
                    )}
                  >
                    <span>{day}</span>
                    {taskStatus === "done" && <span className="absolute -top-0.5 -right-0.5"><CheckCircle className="h-3 w-3 text-green-500" /></span>}
                    {taskStatus === "partial" && <span className="absolute -top-0.5 -right-0.5"><Circle className="h-3 w-3 text-muted-foreground" /></span>}
                    {isMilestone && <span className="absolute -top-0.5 -left-0.5 text-[8px]">{"◆"}</span>}
                  </div>
                )
              })}
            </div>
          </div>
        )}

        {/* Current Phase Info */}
        {phases.length > 0 && (() => {
          const todayStr = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, "0")}-${String(today.getDate()).padStart(2, "0")}`
          const current = phases.find(p => p.start_date && p.end_date && todayStr >= p.start_date && todayStr <= p.end_date)
          if (!current) return null
          return (
          <div className="mt-4 p-4 rounded-lg border border-border bg-card">
            <div className="flex items-center gap-2 mb-2">
              <Layers className="h-4 w-4 text-primary" />
              <h3 className="font-medium text-sm">当前阶段</h3>
            </div>
            <div className="flex items-center gap-3">
              <div className="w-2 h-8 rounded-full bg-blue-500" />
              <div>
                <p className="text-sm font-medium">{current.name}</p>
                <p className="text-xs text-muted-foreground">
                  {current.start_date} ~ {current.end_date}
                </p>
              </div>
              <div className="ml-auto text-right">
                <div className="text-sm font-bold">{Math.round((current.progress ?? 0) * 100)}%</div>
                <p className="text-xs text-muted-foreground">进度</p>
              </div>
            </div>
          </div>
        )})()}

        {/* Key Node Alert */}
        {data?.milestones && data.milestones.length > 0 && (
          <div className="mt-4 p-4 rounded-lg border border-border bg-yellow-500/5">
            <div className="flex items-center gap-2 mb-2">
              <Calendar className="h-4 w-4 text-yellow-600" />
              <h3 className="font-medium text-sm text-yellow-800">关键节点提醒</h3>
            </div>
            {data.milestones.slice(0, 2).map((m, i) => (
              <p key={i} className="text-sm text-yellow-700">{m.date} — {m.description}</p>
            ))}
          </div>
        )}

        {/* Legend */}
        <div className="mt-4 p-4 rounded-lg border border-border bg-card">
          <h3 className="text-sm font-medium mb-3">图例</h3>
          <div className="grid grid-cols-2 gap-2">
            <div className="flex items-center gap-2"><div className="w-4 h-4 rounded bg-primary" /><span className="text-sm text-muted-foreground">今天</span></div>
            <div className="flex items-center gap-2"><div className="w-4 h-4 rounded bg-yellow-500/10 border border-yellow-500/20" /><span className="text-sm text-muted-foreground">关键节点</span></div>
            <div className="flex items-center gap-2"><CheckCircle className="h-4 w-4 text-green-500" /><span className="text-sm text-muted-foreground">任务已完成</span></div>
            <div className="flex items-center gap-2"><Circle className="h-4 w-4 text-muted-foreground" /><span className="text-sm text-muted-foreground">有待办任务</span></div>
          </div>
        </div>
      </div>
    </AppLayout>
  )
}