"use client"

import { useState } from "react"
import { AppLayout } from "@/components/app-layout"
import { BarChart3, TrendingUp, Target, AlertCircle, Sparkles, Check, Edit3, Lightbulb } from "lucide-react"

export default function ReportsPage() {
  const [activeTab, setActiveTab] = useState<"daily" | "weekly" | "monthly">("daily")

  const stats = [
    { label: "任务完成率", value: "85%", trend: "+5%" },
    { label: "专注时长", value: "156分钟", trend: "+23%" },
    { label: "连续天数", value: "7天", trend: "+2天" },
    { label: "建议采纳率", value: "72%", trend: "+8%" },
  ]

  const adjustmentPatterns = [
    { tag: "时间压力", count: 2, trend: "↑ 本周增加", description: "因外部事务主动缩减任务量" },
    { tag: "进度超前", count: 1, trend: "→ 持平", description: "提前完成阶段目标，申请加速" },
  ]

  return (
    <AppLayout>
      <div className="p-6">
        {/* Header */}
        <div className="mb-6">
          <h1 className="text-xl font-semibold mb-1">数据报告</h1>
          <p className="text-sm text-muted-foreground">日/周/月洞察与分析</p>
        </div>

        {/* Tab Switcher */}
        <div className="flex gap-1 mb-6 p-1 rounded-lg bg-muted w-fit">
          {(["daily", "weekly", "monthly"] as const).map((tab) => (
            <button
              key={tab}
              onClick={() => setActiveTab(tab)}
              className={`px-4 py-1.5 rounded-md text-sm transition-colors ${
                activeTab === tab ? "bg-background shadow-sm font-medium" : "text-muted-foreground hover:text-foreground"
              }`}
            >
              {tab === "daily" ? "日报" : tab === "weekly" ? "周报" : "月报"}
            </button>
          ))}
        </div>

        {/* Stats */}
        <div className="grid grid-cols-4 gap-4 mb-6">
          {stats.map((stat, index) => (
            <div key={index} className="p-4 rounded-lg border border-border bg-card">
              <div className="text-sm text-muted-foreground mb-1">{stat.label}</div>
              <div className="text-2xl font-bold mb-1">{stat.value}</div>
              <div className="text-xs text-green-600 flex items-center gap-1">
                <TrendingUp className="h-3 w-3" />
                {stat.trend}
              </div>
            </div>
          ))}
        </div>

        {/* AI Insights */}
        <div className="mb-6 p-5 rounded-lg border border-border bg-card">
          <div className="flex items-center gap-2 mb-4">
            <Target className="h-5 w-5 text-primary" />
            <h2 className="font-semibold">AI 洞察</h2>
          </div>
          <div className="space-y-3">
            <div className="flex items-start gap-3">
              <div className="p-1.5 rounded-md bg-green-500/10 text-green-600 mt-0.5">
                <TrendingUp className="h-3 w-3" />
              </div>
              <div>
                <p className="text-sm font-medium">趋势向好</p>
                <p className="text-sm text-muted-foreground">任务完成率连续 3 天提升，专注时长保持稳定，说明当前规划节奏适合你。</p>
              </div>
            </div>
            <div className="flex items-start gap-3">
              <div className="p-1.5 rounded-md bg-yellow-500/10 text-yellow-600 mt-0.5">
                <AlertCircle className="h-3 w-3" />
              </div>
              <div>
                <p className="text-sm font-medium">需要注意</p>
                <p className="text-sm text-muted-foreground">统计心理学专项训练进度落后于规划，建议适当调整时间分配。</p>
              </div>
            </div>
          </div>
        </div>

        {/* Adjustment Pattern Analysis */}
        <div className="mb-6 p-5 rounded-lg border border-border bg-card">
          <div className="flex items-center gap-2 mb-4">
            <Edit3 className="h-5 w-5 text-primary" />
            <h2 className="font-semibold">调整模式分析</h2>
          </div>
          <p className="text-sm text-muted-foreground mb-4">本周你共调整了 3 次规划，其中有 2 次是缩减任务量，是否考虑重新评估每日总负荷？</p>
          <div className="space-y-2">
            {adjustmentPatterns.map((pattern, i) => (
              <div key={i} className="flex items-center justify-between p-3 rounded-md bg-muted/50">
                <div className="flex items-center gap-3">
                  <div className="p-1.5 rounded-md bg-primary/10 text-primary">
                    <Lightbulb className="h-3 w-3" />
                  </div>
                  <div>
                    <p className="text-sm font-medium">{pattern.tag}</p>
                    <p className="text-xs text-muted-foreground">{pattern.description}</p>
                  </div>
                </div>
                <div className="flex items-center gap-2">
                  <span className="text-sm font-medium">{pattern.count}次</span>
                  <span className="text-xs text-muted-foreground">{pattern.trend}</span>
                </div>
              </div>
            ))}
          </div>
        </div>

        {/* AI Suggestions for Tomorrow */}
        <div className="mb-6 p-5 rounded-lg border border-primary/20 bg-primary/5">
          <div className="flex items-center gap-2 mb-3">
            <Sparkles className="h-5 w-5 text-primary" />
            <h2 className="font-semibold">明日建议</h2>
          </div>
          <div className="space-y-2">
            {[
              "将统计心理学训练拆分为 2 个 25 分钟番茄钟，降低单次压力",
              "明日上午优先完成 P0 任务，下午处理 P1 任务",
              "建议明日增加 15 分钟长难句专项训练（基于本周调整模式分析）",
            ].map((suggestion, i) => (
              <div key={i} className="flex items-start gap-2 p-2">
                <div className="p-1 rounded bg-primary/10 text-primary mt-0.5">
                  <Check className="h-3 w-3" />
                </div>
                <p className="text-sm">{suggestion}</p>
              </div>
            ))}
          </div>
          <button className="mt-3 flex items-center gap-1.5 px-3 py-1.5 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 transition-colors">
            <Check className="h-3 w-3" />
            一键采纳所有建议
          </button>
        </div>

        {/* History */}
        <div>
          <h2 className="text-sm font-medium mb-3">历史报告</h2>
          <div className="space-y-2">
            {["2026-06-03", "2026-06-02", "2026-06-01", "2026-05-31", "2026-05-30"].map((date, index) => (
              <div key={index} className="flex items-center justify-between p-4 rounded-lg border border-border bg-card hover:bg-muted/50 transition-colors cursor-pointer">
                <div className="flex items-center gap-3">
                  <BarChart3 className="h-4 w-4 text-muted-foreground" />
                  <span className="text-sm font-medium">{date}</span>
                </div>
                <span className="text-xs text-muted-foreground">已完成</span>
              </div>
            ))}
          </div>
        </div>
      </div>
    </AppLayout>
  )
}