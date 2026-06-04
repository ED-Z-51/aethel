"use client"

import { AppLayout } from "@/components/app-layout"
import { DashboardMetricsPanel } from "@/components/dashboard-metrics"
import { Sparkles, MessageSquare, Kanban, Clock, CheckSquare, Calendar, Users, BarChart3 } from "lucide-react"
import Link from "next/link"
import type { DashboardMetrics } from "@/lib/types"

export default function HomePage() {
  const metrics: DashboardMetrics = {
    todayTasks: { total: 12, completed: 10 },
    completionRate: 0.85,
    focusMinutes: 156,
    streakDays: 7,
    weeklyTrend: [
      { date: "05-29", rate: 0.6 }, { date: "05-30", rate: 0.75 },
      { date: "05-31", rate: 0.8 }, { date: "06-01", rate: 0.7 },
      { date: "06-02", rate: 0.85 }, { date: "06-03", rate: 0.9 },
      { date: "06-04", rate: 0.83 },
    ],
    phaseProgress: { name: "第一阶段：基础巩固", progress: 0.5, start: "2026.06.03", end: "2026.07.15" },
    recentAdjustments: [
      {
        id: "adj-1", planId: "plan-1",
        reason: "最近学校有考试，每天只能投入2小时",
        suggestedChanges: [],
        aiReasoning: "",
        intentionTag: "时间压力",
        status: "accepted",
        createdAt: "2026-06-04",
      },
    ],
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
          <DashboardMetricsPanel metrics={metrics} />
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