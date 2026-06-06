"use client"

import { useEffect, useState } from "react"
import { AppLayout } from "@/components/app-layout"
import { BarChart3, TrendingUp, Target, AlertCircle, Sparkles, Check, Edit3, Lightbulb, Loader2 } from "lucide-react"
import { reportsApi } from "@/lib/api"
import type { ApiDailyReport } from "@/lib/types"

export default function ReportsPage() {
  const [activeTab, setActiveTab] = useState<"daily" | "weekly" | "monthly">("daily")
  const [report, setReport] = useState<ApiDailyReport | null>(null)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    loadReport()
  }, [activeTab])

  const loadReport = async () => {
    setLoading(true)
    try {
      const periodMap = { daily: "daily", weekly: "weekly", monthly: "monthly" } as const
      const res = await reportsApi.getDaily(undefined, periodMap[activeTab])
      if (res.code === 200 && res.data) {
        setReport(res.data)
      }
    } catch {
      // ignore
    } finally {
      setLoading(false)
    }
  }

  if (loading) {
    return (
      <AppLayout>
        <div className="flex items-center justify-center min-h-[60vh]">
          <Loader2 className="h-8 w-8 animate-spin text-muted-foreground" />
        </div>
      </AppLayout>
    )
  }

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
          <div className="p-4 rounded-lg border border-border bg-card">
            <div className="text-sm text-muted-foreground mb-1">任务完成率</div>
            <div className="text-2xl font-bold mb-1">{Math.round((report?.stats.completion_rate ?? 0) * 100)}%</div>
            <div className="text-xs text-green-600 flex items-center gap-1">
              <TrendingUp className="h-3 w-3" />当日
            </div>
          </div>
          <div className="p-4 rounded-lg border border-border bg-card">
            <div className="text-sm text-muted-foreground mb-1">专注时长</div>
            <div className="text-2xl font-bold mb-1">{report?.stats.focus_minutes ?? 0}分钟</div>
            <div className="text-xs text-green-600 flex items-center gap-1">
              <TrendingUp className="h-3 w-3" />今日累计
            </div>
          </div>
          <div className="p-4 rounded-lg border border-border bg-card">
            <div className="text-sm text-muted-foreground mb-1">连续天数</div>
            <div className="text-2xl font-bold mb-1">{report?.stats.streak_days ?? 0}天</div>
            <div className="text-xs text-green-600 flex items-center gap-1">
              <TrendingUp className="h-3 w-3" />最长连续
            </div>
          </div>
          <div className="p-4 rounded-lg border border-border bg-card">
            <div className="text-sm text-muted-foreground mb-1">建议采纳率</div>
            <div className="text-2xl font-bold mb-1">{Math.round((report?.stats.adoption_rate ?? 0) * 100)}%</div>
            <div className="text-xs text-green-600 flex items-center gap-1">
              <TrendingUp className="h-3 w-3" />总体
            </div>
          </div>
        </div>

        {/* 动态日期 */}
        <div className="mb-4 text-xs text-muted-foreground">
          报告日期：{report?.date ?? "今日"}
        </div>

        {/* AI Insights */}
        <div className="mb-6 p-5 rounded-lg border border-border bg-card">
          <div className="flex items-center gap-2 mb-4">
            <Target className="h-5 w-5 text-primary" />
            <h2 className="font-semibold">AI 洞察</h2>
          </div>
          <div className="space-y-3">
            {report?.ai_insights.strengths.map((s, i) => (
              <div key={`s-${i}`} className="flex items-start gap-3">
                <div className="p-1.5 rounded-md bg-green-500/10 text-green-600 mt-0.5">
                  <TrendingUp className="h-3 w-3" />
                </div>
                <div>
                  <p className="text-sm font-medium">{s.title}</p>
                  <p className="text-sm text-muted-foreground">{s.description}</p>
                </div>
              </div>
            ))}
            {report?.ai_insights.risks.map((r, i) => (
              <div key={`r-${i}`} className="flex items-start gap-3">
                <div className="p-1.5 rounded-md bg-yellow-500/10 text-yellow-600 mt-0.5">
                  <AlertCircle className="h-3 w-3" />
                </div>
                <div>
                  <p className="text-sm font-medium">{r.title}</p>
                  <p className="text-sm text-muted-foreground">{r.description}</p>
                </div>
              </div>
            ))}
          </div>
        </div>

        {/* Adjustment Pattern Analysis */}
        <div className="mb-6 p-5 rounded-lg border border-border bg-card">
          <div className="flex items-center gap-2 mb-4">
            <Edit3 className="h-5 w-5 text-primary" />
            <h2 className="font-semibold">调整模式分析</h2>
          </div>
          {report?.adjustment_patterns && report.adjustment_patterns.length > 0 ? (
            <>
              <p className="text-sm text-muted-foreground mb-4">
                共 {report.adjustment_patterns.reduce((s, p) => s + p.count, 0)} 次调整
              </p>
              <div className="space-y-2">
                {report.adjustment_patterns.map((pattern, i) => (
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
                      <span className="text-xs text-muted-foreground">
                        {pattern.trend === "up" ? "↑ 增加" : pattern.trend === "down" ? "↓ 减少" : "→ 持平"}
                      </span>
                    </div>
                  </div>
                ))}
              </div>
            </>
          ) : (
            <p className="text-sm text-muted-foreground">暂无调整记录</p>
          )}
        </div>

        {/* AI Suggestions */}
        <div className="mb-6 p-5 rounded-lg border border-primary/20 bg-primary/5">
          <div className="flex items-center gap-2 mb-3">
            <Sparkles className="h-5 w-5 text-primary" />
            <h2 className="font-semibold">AI 建议</h2>
          </div>
          {report?.suggestions && report.suggestions.length > 0 ? (
            <div className="space-y-2">
              {report.suggestions.map((suggestion, i) => (
                <div key={i} className="flex items-start gap-2 p-2">
                  <div className="p-1 rounded bg-primary/10 text-primary mt-0.5">
                    <Check className="h-3 w-3" />
                  </div>
                  <p className="text-sm">{suggestion}</p>
                </div>
              ))}
            </div>
          ) : (
            <p className="text-sm text-muted-foreground">暂无建议</p>
          )}
        </div>
      </div>
    </AppLayout>
  )
}