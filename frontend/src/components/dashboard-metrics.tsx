"use client"

import { useMemo } from "react"
import { Sparkles, TrendingUp, Clock, CheckSquare, Flame, AlertTriangle, MessageSquare, PieChart, CalendarDays, Layers } from "lucide-react"
import type { DashboardMetrics, PlanAdjustment } from "@/lib/types"

interface DashboardProps {
  metrics: DashboardMetrics
}

export function DashboardMetricsPanel({ metrics }: DashboardProps) {
  return (
    <div className="space-y-6">
      {/* ── 核心指标卡片 ── */}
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

      {/* ── 第二行：阶段进度 + 周趋势 ── */}
      <div className="grid grid-cols-2 gap-4">
        <div className="p-4 rounded-lg border border-border bg-card">
          <h3 className="text-sm font-medium mb-3">当前阶段进度</h3>
          <div className="flex items-center justify-between mb-2">
            <span className="text-sm text-muted-foreground truncate">{metrics.phaseProgress.name || "无"}</span>
            <span className="text-sm font-medium">{Math.round(metrics.phaseProgress.progress * 100)}%</span>
          </div>
          <div className="h-2.5 rounded-full bg-muted overflow-hidden mb-2">
            <div
              className="h-full bg-primary transition-all rounded-full"
              style={{ width: metrics.phaseProgress.progress * 100 + "%" }}
            />
          </div>
          <p className="text-xs text-muted-foreground">
            {metrics.phaseProgress.start || "—"} ~ {metrics.phaseProgress.end || "—"}
          </p>
        </div>

        <div className="p-4 rounded-lg border border-border bg-card">
          <h3 className="text-sm font-medium mb-3">本周完成率趋势</h3>
          <div className="flex items-end gap-1.5 h-20">
            {metrics.weeklyTrend.map((day, i) => (
              <div key={i} className="flex-1 flex flex-col items-center gap-1">
                <div
                  className="w-full rounded-sm bg-primary/80 transition-all"
                  style={{ height: Math.max(day.rate * 100, 2) + "%" }}
                />
                <span className="text-[10px] text-muted-foreground">{day.date.slice(-2)}</span>
              </div>
            ))}
          </div>
        </div>
      </div>

      {/* ── 第三行：三个图表 ── */}
      <div className="grid grid-cols-3 gap-4">
        {/* 1. 精力分配饼图 */}
        <PieChartCard tagsDistribution={metrics.tagsDistribution} />

        {/* 2. 效率日历热力图 */}
        <HeatmapCard dailyCompletion30d={metrics.dailyCompletion30d} />

        {/* 3. 规划阶段进度甘特图 */}
        <GanttCard phases={metrics.phases} />
      </div>

      {/* ── 近期调整动态 ── */}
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
                    <span className="text-[10px] text-muted-foreground">{adj.createdAt?.substring(0, 10)}</span>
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

// ============================================================
// 子组件
// ============================================================

function MetricCard({
  icon: Icon, label, value, subtext, color,
}: {
  icon: any; label: string; value: string; subtext: string; color: string
}) {
  const colorMap: Record<string, string> = {
    primary: "bg-primary/10 text-primary",
    green: "bg-green-500/10 text-green-600",
    yellow: "bg-yellow-500/10 text-yellow-600",
    blue: "bg-blue-500/10 text-blue-600",
    orange: "bg-orange-500/10 text-orange-600",
  }
  return (
    <div className="p-4 rounded-lg border border-border bg-card">
      <div className={"p-1.5 rounded-md w-fit mb-2 " + (colorMap[color] || colorMap.primary)}>
        <Icon className="h-4 w-4" />
      </div>
      <div className="text-2xl font-bold mb-0.5">{value}</div>
      <div className="text-xs text-muted-foreground">{label} / {subtext}</div>
    </div>
  )
}

/** ① 精力分配饼图 — 使用 SVG */
function PieChartCard({ tagsDistribution }: { tagsDistribution?: { name: string; value: number }[] }) {
  const total = useMemo(() =>
    (tagsDistribution || []).reduce((s, t) => s + t.value, 0),
    [tagsDistribution]
  )

  if (!tagsDistribution || tagsDistribution.length === 0 || total === 0) {
    return (
      <ChartCard icon={PieChart} title="精力分配">
        <div className="flex items-center justify-center h-[140px] text-xs text-muted-foreground">
          暂无数据
        </div>
      </ChartCard>
    )
  }

  // 用 conic-gradient 画饼图
  let gradientParts: string[] = []
  let angleSum = 0
  const colors = ["hsl(220,80%,60%)", "hsl(160,60%,50%)", "hsl(40,90%,55%)", "hsl(340,70%,55%)", "hsl(280,50%,60%)", "hsl(10,70%,60%)"]

  tagsDistribution.forEach((item, i) => {
    const angle = (item.value / total) * 360
    const color = colors[i % colors.length]
    if (angle > 0) {
      gradientParts.push(`${color} ${angleSum}deg ${angleSum + angle}deg`)
      angleSum += angle
    }
  })

  return (
    <ChartCard icon={PieChart} title="精力分配">
      <div className="flex items-center gap-4">
        <div
          className="w-[100px] h-[100px] rounded-full flex-shrink-0"
          style={{ background: `conic-gradient(${gradientParts.join(", ")})` }}
        />
        <div className="flex-1 space-y-1.5 min-w-0">
          {tagsDistribution.map((item, i) => (
            <div key={i} className="flex items-center gap-2 text-xs">
              <div className="w-2.5 h-2.5 rounded-sm flex-shrink-0" style={{ backgroundColor: colors[i % colors.length] }} />
              <span className="text-muted-foreground truncate">{item.name}</span>
              <span className="ml-auto font-medium tabular-nums">{Math.round((item.value / total) * 100)}%</span>
            </div>
          ))}
        </div>
      </div>
    </ChartCard>
  )
}

/** ② 效率日历热力图 — 30 天彩色方块 */
function HeatmapCard({ dailyCompletion30d }: { dailyCompletion30d?: { date: string; rate: number }[] }) {
  if (!dailyCompletion30d || dailyCompletion30d.length === 0) {
    return (
      <ChartCard icon={CalendarDays} title="效率日历">
        <div className="flex items-center justify-center h-[140px] text-xs text-muted-foreground">
          暂无数据
        </div>
      </ChartCard>
    )
  }

  const getColor = (rate: number): string => {
    if (rate === 0) return "bg-gray-100 dark:bg-gray-800"
    if (rate >= 0.9) return "bg-green-500"
    if (rate >= 0.7) return "bg-green-400"
    if (rate >= 0.5) return "bg-green-300"
    if (rate >= 0.3) return "bg-yellow-300"
    return "bg-red-300"
  }

  return (
    <ChartCard icon={CalendarDays} title="效率日历（近30天）">
      <div className="grid grid-cols-6 gap-1">
        {dailyCompletion30d.map((day, i) => (
          <div
            key={i}
            className={`aspect-square rounded-sm ${getColor(day.rate)} relative group cursor-default`}
            title={`${day.date}: ${Math.round(day.rate * 100)}%`}
          >
            {/* Tooltip on hover via title */}
          </div>
        ))}
      </div>
      {/* 色阶图例 */}
      <div className="flex items-center gap-1.5 mt-2 text-[10px] text-muted-foreground">
        <span>低</span>
        <div className="w-3 h-3 rounded-sm bg-gray-100 dark:bg-gray-800" />
        <div className="w-3 h-3 rounded-sm bg-red-300" />
        <div className="w-3 h-3 rounded-sm bg-yellow-300" />
        <div className="w-3 h-3 rounded-sm bg-green-300" />
        <div className="w-3 h-3 rounded-sm bg-green-400" />
        <div className="w-3 h-3 rounded-sm bg-green-500" />
        <span>高</span>
      </div>
    </ChartCard>
  )
}

/** ③ 甘特图 — 规划阶段进度条 */
function GanttCard({ phases }: { phases?: { name: string; progress: number; startDate?: string | null; endDate?: string | null }[] }) {
  if (!phases || phases.length === 0) {
    return (
      <ChartCard icon={Layers} title="阶段进度">
        <div className="flex items-center justify-center h-[140px] text-xs text-muted-foreground">
          暂无规划
        </div>
      </ChartCard>
    )
  }

  const phaseColors = ["bg-blue-500", "bg-emerald-500", "bg-amber-500", "bg-rose-500", "bg-violet-500"]

  return (
    <ChartCard icon={Layers} title="阶段进度（甘特图）">
      <div className="space-y-2.5">
        {phases.map((phase, i) => (
          <div key={i} className="space-y-1">
            <div className="flex items-center justify-between text-xs">
              <span className="font-medium truncate mr-2">{phase.name}</span>
              <span className="text-muted-foreground flex-shrink-0">{Math.round(phase.progress * 100)}%</span>
            </div>
            <div className="h-4 rounded-md bg-muted overflow-hidden flex">
              {/* 已完成部分 */}
              <div
                className={`h-full ${phaseColors[i % phaseColors.length]} transition-all rounded-l-md`}
                style={{ width: `${phase.progress * 100}%` }}
              />
              {/* 未完成部分（添加微妙的条纹感） */}
            </div>
          </div>
        ))}
      </div>
    </ChartCard>
  )
}

/** 图表卡片容器 */
function ChartCard({ icon: Icon, title, children }: { icon: any; title: string; children: React.ReactNode }) {
  return (
    <div className="p-4 rounded-lg border border-border bg-card">
      <div className="flex items-center gap-2 mb-3">
        <Icon className="h-4 w-4 text-muted-foreground" />
        <h3 className="text-sm font-medium">{title}</h3>
      </div>
      {children}
    </div>
  )
}
