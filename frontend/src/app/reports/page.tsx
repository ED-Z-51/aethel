"use client"

import { AppLayout } from "@/components/app-layout"
import { BarChart3, TrendingUp, Target, AlertCircle } from "lucide-react"

export default function ReportsPage() {
  const stats = [
    { label: "任务完成率", value: "85%", trend: "+5%" },
    { label: "专注时长", value: "156分钟", trend: "+23%" },
    { label: "连续天数", value: "7天", trend: "+2天" },
    { label: "建议采纳率", value: "72%", trend: "+8%" },
  ]

  return (
    <AppLayout>
      <div className="p-6">
        {/* Header */}
        <div className="mb-6">
          <div className="flex items-center gap-2 mb-1">
            <BarChart3 className="h-5 w-5" />
            <h1 className="text-xl font-semibold">数据报告</h1>
          </div>
          <p className="text-sm text-muted-foreground">日/周/月洞察与分析</p>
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
          <div className="flex items-center gap-2 mb-3">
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
                <p className="text-sm text-muted-foreground">
                  任务完成率连续 3 天提升，专注时长保持稳定。
                </p>
              </div>
            </div>
            <div className="flex items-start gap-3">
              <div className="p-1.5 rounded-md bg-yellow-500/10 text-yellow-600 mt-0.5">
                <AlertCircle className="h-3 w-3" />
              </div>
              <div>
                <p className="text-sm font-medium">需要注意</p>
                <p className="text-sm text-muted-foreground">
                  统计心理学专项训练进度落后于规划，建议适当调整时间分配。
                </p>
              </div>
            </div>
          </div>
        </div>

        {/* Daily Reports */}
        <div>
          <h2 className="text-sm font-medium mb-3">历史报告</h2>
          <div className="space-y-2">
            {[
              { date: "2026-06-03", status: "已完成" },
              { date: "2026-06-02", status: "已完成" },
              { date: "2026-06-01", status: "已完成" },
              { date: "2026-05-31", status: "已完成" },
              { date: "2026-05-30", status: "已完成" },
            ].map((report, index) => (
              <div
                key={index}
                className="flex items-center justify-between p-4 rounded-lg border border-border bg-card hover:bg-muted/50 transition-colors cursor-pointer"
              >
                <div className="flex items-center gap-3">
                  <BarChart3 className="h-4 w-4 text-muted-foreground" />
                  <span className="text-sm font-medium">{report.date}</span>
                </div>
                <div className="flex items-center gap-3">
                  <span className="text-xs text-muted-foreground">{report.status}</span>
                  <div className="p-1.5 rounded-md bg-muted">
                    <TrendingUp className="h-3 w-3" />
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>
    </AppLayout>
  )
}