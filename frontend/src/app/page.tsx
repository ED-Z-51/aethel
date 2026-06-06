"use client"

import { AppLayout } from "@/components/app-layout"
import { DashboardMetricsPanel } from "@/components/dashboard-metrics"
import { Sparkles, MessageSquare, Kanban, Clock, CheckSquare, Calendar, Users, BarChart3 } from "lucide-react"
import Link from "next/link"
import { useEffect, useState } from "react"
import { dashboardApi } from "@/lib/api"
import { useAuthStore } from "@/lib/store"
import type { DashboardMetrics } from "@/lib/types"

export default function HomePage() {
  const { isLoggedIn, restoreSession } = useAuthStore()
  const [metrics, setMetrics] = useState<DashboardMetrics | null>(null)
  const [metricsLoaded, setMetricsLoaded] = useState(false)

  useEffect(() => {
    restoreSession()
  }, [restoreSession])

  useEffect(() => {
    if (!isLoggedIn) return
    // 5秒超时保护，防止 loading 卡死
    const timer = setTimeout(() => setMetricsLoaded(true), 5000)
    loadData().finally(() => {
      clearTimeout(timer)
      setMetricsLoaded(true)
    })
    return () => clearTimeout(timer)
  }, [isLoggedIn])

  const loadData = async () => {
    try {
      const res = await dashboardApi.getMetrics()
      if (res.code === 200 && res.data) {
        setMetrics(res.data)
      }
    } catch {
      // 静默失败
    }
  }

  const features = [
    { icon: MessageSquare, title: "AI 对话", description: "与规划 Agent 进行自然对话，获得个性化的成长建议", href: "/chat" },
    { icon: Kanban, title: "智能规划", description: "基于目标生成结构化规划，支持动态调整", href: "/planning" },
    { icon: Clock, title: "番茄钟", description: "专注计时，自动记录学习数据", href: "/timer" },
    { icon: CheckSquare, title: "待办清单", description: "与规划联动，自动同步每日任务", href: "/todos" },
    { icon: Calendar, title: "同步日历", description: "时间块视图，关键节点高亮", href: "/calendar" },
    { icon: Users, title: "定制 Agent", description: "创建专属助理，与规划 Agent 协同工作", href: "/agents" },
  ]

  return (
    <AppLayout>
      <div className="p-8">
        {/* Welcome */}
        <div className="max-w-5xl mx-auto mb-8">
          <div className="flex items-center gap-2 mb-4">
            <Sparkles className="h-5 w-5 text-muted-foreground" />
            <span className="text-sm text-muted-foreground">欢迎回来</span>
          </div>
          <h1 className="text-3xl font-bold mb-2">欢迎使用 Aethel</h1>
          <p className="text-muted-foreground">有记忆、会成长、可组队的 AI 伙伴</p>
        </div>

        {/* Dashboard Metrics */}
        <div className="max-w-5xl mx-auto mb-10">
          {metrics ? (
            <DashboardMetricsPanel metrics={metrics} />
          ) : metricsLoaded ? (
            <div className="p-8 text-center text-muted-foreground">
              <BarChart3 className="h-8 w-8 mx-auto mb-2 opacity-50" />
              <p className="text-sm">暂无数据，开始使用后会在这里展示指标</p>
            </div>
          ) : (
            <div className="p-8 text-center text-muted-foreground">
              <BarChart3 className="h-8 w-8 mx-auto mb-2 opacity-50" />
              <p className="text-sm">
                {isLoggedIn ? "加载中..." : "请先登录以查看数据"}
              </p>
            </div>
          )}
        </div>

        {/* Features Grid */}
        <div className="max-w-5xl mx-auto">
          <h2 className="text-lg font-semibold mb-4">功能概览</h2>
          <div className="grid grid-cols-3 gap-4">
            {features.map((feature) => {
              const Icon = feature.icon
              return (
                <Link key={feature.href} href={feature.href} className="group p-5 rounded-lg border border-border bg-card hover:border-border/80 transition-all">
                  <div className="p-2 rounded-md bg-muted w-fit mb-3">
                    <Icon className="h-4 w-4" />
                  </div>
                  <h3 className="font-medium mb-1 group-hover:text-primary transition-colors">{feature.title}</h3>
                  <p className="text-sm text-muted-foreground">{feature.description}</p>
                </Link>
              )
            })}
          </div>
        </div>
      </div>
    </AppLayout>
  )
}