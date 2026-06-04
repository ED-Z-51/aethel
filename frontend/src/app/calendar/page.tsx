"use client"

import { AppLayout } from "@/components/app-layout"
import { Calendar } from "lucide-react"

export default function CalendarPage() {
  const days = Array.from({ length: 30 }, (_, i) => i + 1)
  const today = 3
  const milestones = [7, 14, 21, 28]

  return (
    <AppLayout>
      <div className="p-6">
        {/* Header */}
        <div className="mb-6">
          <div className="flex items-center gap-2 mb-1">
            <Calendar className="h-5 w-5" />
            <h1 className="text-xl font-semibold">日历</h1>
          </div>
          <p className="text-sm text-muted-foreground">时间块视图，关键节点高亮</p>
        </div>

        {/* Calendar Grid */}
        <div className="p-4 rounded-lg border border-border bg-card">
          {/* Days Header */}
          <div className="grid grid-cols-7 gap-1 mb-2">
            {["日", "一", "二", "三", "四", "五", "六"].map((day) => (
              <div key={day} className="text-center text-xs text-muted-foreground py-2">
                {day}
              </div>
            ))}
          </div>

          {/* Calendar Days */}
          <div className="grid grid-cols-7 gap-1">
            {/* Empty cells for days before the 1st */}
            {[...Array(3)].map((_, i) => (
              <div key={`empty-${i}`} className="aspect-square" />
            ))}

            {/* Days */}
            {days.map((day) => {
              const isToday = day === today
              const isMilestone = milestones.includes(day)

              return (
                <div
                  key={day}
                  className={`aspect-square rounded-lg flex items-center justify-center text-sm transition-colors ${
                    isToday
                      ? "bg-primary text-primary-foreground font-semibold"
                      : isMilestone
                      ? "bg-yellow-500/10 text-yellow-600 border border-yellow-500/20"
                      : "hover:bg-muted"
                  }`}
                >
                  {day}
                </div>
              )
            })}
          </div>
        </div>

        {/* Key Node Alert */}
        <div className="mt-6 p-4 rounded-lg border border-border bg-yellow-500/5">
          <div className="flex items-center gap-2 mb-2">
            <Calendar className="h-4 w-4 text-yellow-600" />
            <h3 className="font-medium text-yellow-900">关键节点提醒</h3>
          </div>
          <p className="text-sm text-yellow-800">
            7月7日（第7天）为第一阶段节点，请提前准备好第一阶段总结报告。
          </p>
        </div>

        {/* Legend */}
        <div className="mt-6 p-4 rounded-lg border border-border bg-card">
          <h3 className="text-sm font-medium mb-3">图例</h3>
          <div className="space-y-2">
            <div className="flex items-center gap-2">
              <div className="w-4 h-4 rounded bg-primary" />
              <span className="text-sm text-muted-foreground">今天</span>
            </div>
            <div className="flex items-center gap-2">
              <div className="w-4 h-4 rounded bg-yellow-500/10 border border-yellow-500/20" />
              <span className="text-sm text-muted-foreground">关键节点</span>
            </div>
          </div>
        </div>
      </div>
    </AppLayout>
  )
}