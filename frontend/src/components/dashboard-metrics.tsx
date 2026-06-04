"use client"

import { Sparkles, TrendingUp, Clock, CheckSquare, Flame, AlertTriangle, MessageSquare } from "lucide-react"
import type { DashboardMetrics, PlanAdjustment } from "@/lib/types"

interface DashboardProps {
  metrics: DashboardMetrics
}

export function DashboardMetricsPanel({ metrics }: DashboardProps) {
  return (
    <div className="space-y-6">
      <div className="grid grid-cols-4 gap-4">
        <MetricCard
          icon={CheckSquare}
          label="今日任务"
          value={metrics.todayTasks.completed + "/" + metrics.todayTasks.total}
          subtext="已完成"
          color="primary"
        />
        <MetricCard
          icon={TrendingUp}
          label="完成率"
          value={Math.round(metrics.completionRate * 100) + "%"}
          subtext={metrics.completionRate >= 0.7 ? "良好" : "需关注"}
          color={metrics.completionRate >= 0.7 ? "green" : "yellow"}
        />
        <MetricCard
          icon={Clock}
          label="专注时长"
          value={String(metrics.focusMinutes)}
          subtext="分钟"
          color="blue"
        />
        <MetricCard
          icon={Flame}
          label="连续打卡"
          value={String(metrics.streakDays)}
          subtext="天"
          color="orange"
        />
      </div>

      <div className="grid grid-cols-2 gap-4">
        <div className="p-4 rounded-lg border border-border bg-card">
          <h3 className="text-sm font-medium mb-3">当前阶段进度</h3>
          <div className="flex items-center justify-between mb-2">
            <span className="text-sm text-muted-foreground">{metrics.phaseProgress.name}</span>
            <span className="text-sm font-medium">{Math.round(metrics.phaseProgress.progress * 100)}%</span>
          </div>
          <div className="h-2 rounded-full bg-muted overflow-hidden mb-2">
            <div
              className="h-full bg-primary transition-all"
              style={{ width: metrics.phaseProgress.progress * 100 + "%" }}
            />
          </div>
          <p className="text-xs text-muted-foreground">
            {metrics.phaseProgress.start} - {metrics.phaseProgress.end}
          </p>
        </div>

        <div className="p-4 rounded-lg border border-border bg-card">
          <h3 className="text-sm font-medium mb-3">本周完成率趋势</h3>
          <div className="flex items-end gap-1.5 h-20">
            {metrics.weeklyTrend.map((day, i) => (
              <div key={i} className="flex-1 flex flex-col items-center gap-1">
                <div
                  className="w-full rounded-sm bg-primary/80 transition-all"
                  style={{ height: day.rate * 100 + "%" }}
                />
                <span className="text-[10px] text-muted-foreground">{day.date.slice(-2)}</span>
              </div>
            ))}
          </div>
        </div>
      </div>

      {metrics.recentAdjustments.length > 0 && (
        <div className="p-4 rounded-lg border border-border bg-card">
          <div className="flex items-center gap-2 mb-3">
            <AlertTriangle className="h-4 w-4 text-muted-foreground" />
            <h3 className="text-sm font-medium">近期调整动态</h3>
          </div>
          <div className="space-y-2">
            {metrics.recentAdjustments.slice(0, 3).map((adj) => (
              <div key={adj.id} className="flex items-start gap-2 p-2 rounded-md hover:bg-muted/50 transition-colors">
                <div className={"p-1 rounded " + (
                  adj.status === 'accepted' ? 'bg-green-500/10 text-green-600' :
                  adj.status === 'rejected' ? 'bg-red-500/10 text-red-600' :
                  'bg-yellow-500/10 text-yellow-600'
                )}>
                  {adj.status === 'accepted' ? <CheckSquare className="h-3 w-3" /> :
                   adj.status === 'rejected' ? <AlertTriangle className="h-3 w-3" /> :
                   <MessageSquare className="h-3 w-3" />}
                </div>
                <div className="flex-1 min-w-0">
                  <p className="text-sm truncate">{adj.reason}</p>
                  <div className="flex items-center gap-2 mt-0.5">
                    <span className="text-[10px] text-muted-foreground">{adj.createdAt}</span>
                    {adj.intentionTag && (
                      <span className="text-[10px] px-1.5 py-0.5 rounded-full bg-muted text-muted-foreground">
                        {adj.intentionTag}
                      </span>
                    )}
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  )
}

function MetricCard({
  icon: Icon,
  label,
  value,
  subtext,
  color,
}: {
  icon: any
  label: string
  value: string
  subtext: string
  color: "primary" | "green" | "yellow" | "blue" | "orange"
}) {
  const colorMap = {
    primary: "bg-primary/10 text-primary",
    green: "bg-green-500/10 text-green-600",
    yellow: "bg-yellow-500/10 text-yellow-600",
    blue: "bg-blue-500/10 text-blue-600",
    orange: "bg-orange-500/10 text-orange-600",
  }

  return (
    <div className="p-4 rounded-lg border border-border bg-card">
      <div className="flex items-center justify-between mb-2">
        <div className={"p-1.5 rounded-md " + colorMap[color]}>
          <Icon className="h-4 w-4" />
        </div>
      </div>
      <div className="text-2xl font-bold mb-0.5">{value}</div>
      <div className="text-xs text-muted-foreground">{label} / {subtext}</div>
    </div>
  )
}
