"use client"

import { useState } from "react"
import { AppLayout } from "@/components/app-layout"
import { Calendar, ChevronLeft, ChevronRight, Layers, CheckCircle, Circle } from "lucide-react"

interface Phase {
  name: string
  color: string
  startDay: number
  endDay: number
  tasks: { day: number; completed: boolean }[]
}

export default function CalendarPage() {
  const [viewMode, setViewMode] = useState<"default" | "phases">("default")
  const today = 3

  const phases: Phase[] = [
    { name: "第一阶段：基础巩固", color: "bg-blue-500", startDay: 1, endDay: 10,
      tasks: [{ day: 1, completed: true }, { day: 2, completed: true }, { day: 3, completed: false }] },
    { name: "第二阶段：强化提升", color: "bg-green-500", startDay: 11, endDay: 22, tasks: [] },
    { name: "第三阶段：冲刺复习", color: "bg-purple-500", startDay: 23, endDay: 30, tasks: [] },
  ]

  const days = Array.from({ length: 30 }, (_, i) => i + 1)
  const milestones = [7, 14, 21, 28]
  const todayTasks = [
    { day: 1, title: "心理学基础", completed: true },
    { day: 2, title: "实验心理学", completed: true },
    { day: 3, title: "统计心理学", completed: false },
  ]

  const currentPhase = phases.find((p) => today >= p.startDay && today <= p.endDay)
  const getPhaseForDay = (day: number) => phases.find((p) => day >= p.startDay && day <= p.endDay)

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
          <button className="p-1.5 rounded-md hover:bg-muted transition-colors">
            <ChevronLeft className="h-4 w-4" />
          </button>
          <h2 className="font-semibold">2026年6月</h2>
          <button className="p-1.5 rounded-md hover:bg-muted transition-colors">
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
                  className={"flex items-center justify-center text-[10px] text-white font-medium " + phase.color}
                  style={{ width: ((phase.endDay - phase.startDay + 1) / 30) * 100 + "%" }}
                >
                  {phase.name.slice(0, 4)}
                </div>
              ))}
            </div>
          </div>
        )}

        {/* Calendar Grid */}
        <div className="p-4 rounded-lg border border-border bg-card">
          <div className="grid grid-cols-7 gap-1 mb-2">
            {["日", "一", "二", "三", "四", "五", "六"].map((day) => (
              <div key={day} className="text-center text-xs text-muted-foreground py-2">{day}</div>
            ))}
          </div>
          <div className="grid grid-cols-7 gap-1">
            {[...Array(3)].map((_, i) => (
              <div key={"empty-" + i} className="aspect-square" />
            ))}
            {days.map((day) => {
              const isToday = day === today
              const isMilestone = milestones.includes(day)
              const phase = getPhaseForDay(day)
              const dayTasks = todayTasks.filter((t) => t.day === day)
              const allDone = dayTasks.length > 0 && dayTasks.every((t) => t.completed)
              const hasTasks = dayTasks.length > 0 && !allDone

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
                  {viewMode === "phases" && phase && !isToday && (
                    <div className={"absolute bottom-1 w-1.5 h-1.5 rounded-full " + phase.color.replace("bg-", "bg-").replace("-500", "-400")} />
                  )}
                  {allDone && <span className="absolute -top-0.5 -right-0.5"><CheckCircle className="h-3 w-3 text-green-500" /></span>}
                  {hasTasks && <span className="absolute -top-0.5 -right-0.5"><Circle className="h-3 w-3 text-muted-foreground" /></span>}
                  {isMilestone && <span className="absolute -top-0.5 -left-0.5 text-[8px]">{"◆"}</span>}
                </div>
              )
            })}
          </div>
        </div>

        {/* Current Phase Info */}
        {currentPhase && (
          <div className="mt-4 p-4 rounded-lg border border-border bg-card">
            <div className="flex items-center gap-2 mb-2">
              <Layers className="h-4 w-4 text-primary" />
              <h3 className="font-medium text-sm">当前阶段</h3>
            </div>
            <div className="flex items-center gap-3">
              <div className={"w-2 h-8 rounded-full " + currentPhase.color} />
              <div>
                <p className="text-sm font-medium">{currentPhase.name}</p>
                <p className="text-xs text-muted-foreground">第 {today - currentPhase.startDay + 1} 天 / 共 {currentPhase.endDay - currentPhase.startDay + 1} 天</p>
              </div>
              <div className="ml-auto text-right">
                <div className="text-sm font-bold">{Math.round(((today - currentPhase.startDay + 1) / (currentPhase.endDay - currentPhase.startDay + 1)) * 100)}%</div>
                <p className="text-xs text-muted-foreground">进度</p>
              </div>
            </div>
          </div>
        )}

        {/* Key Node Alert */}
        <div className="mt-4 p-4 rounded-lg border border-border bg-yellow-500/5">
          <div className="flex items-center gap-2 mb-2">
            <Calendar className="h-4 w-4 text-yellow-600" />
            <h3 className="font-medium text-sm text-yellow-800">关键节点提醒</h3>
          </div>
          <p className="text-sm text-yellow-700">6月7日（第7天）为第一阶段节点，请提前准备好第一阶段总结报告。</p>
        </div>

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