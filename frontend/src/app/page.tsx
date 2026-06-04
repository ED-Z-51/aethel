"use client"

import { AppLayout } from "@/components/app-layout"
import { ThemeToggle } from "@/components/theme-toggle"
import { useThemeStore } from "@/lib/store"
import { Sparkles, Home, MessageSquare, Kanban, Users, BarChart3, Clock, CheckSquare, Calendar, Settings } from "lucide-react"
import Link from "next/link"

export default function HomePage() {
  const { theme } = useThemeStore()

  const features = [
    {
      icon: MessageSquare,
      title: "AI 对话",
      description: "与规划 Agent 进行自然对话，获得个性化的成长建议",
      href: "/chat",
    },
    {
      icon: Kanban,
      title: "智能规划",
      description: "基于目标生成结构化规划，支持动态调整",
      href: "/planning",
    },
    {
      icon: Clock,
      title: "番茄钟",
      description: "专注计时，自动记录学习数据",
      href: "/timer",
    },
    {
      icon: CheckSquare,
      title: "待办清单",
      description: "与规划联动，自动同步每日任务",
      href: "/todos",
    },
    {
      icon: Calendar,
      title: "同步日历",
      description: "时间块视图，关键节点高亮",
      href: "/calendar",
    },
    {
      icon: Users,
      title: "定制 Agent",
      description: "创建专属助理，与规划 Agent 协同工作",
      href: "/agents",
    },
  ]

  return (
    <AppLayout>
      <div className="p-8">
        {/* Welcome Section */}
        <div className="max-w-4xl mx-auto mb-12">
          <div className="flex items-center gap-2 mb-4">
            <Sparkles className="h-5 w-5 text-muted-foreground" />
            <span className="text-sm text-muted-foreground">欢迎回来</span>
          </div>
          <h1 className="text-3xl font-bold mb-2">欢迎使用 Aethel</h1>
          <p className="text-muted-foreground">有记忆、会成长、可组队的 AI 伙伴</p>
        </div>

        {/* Quick Stats */}
        <div className="max-w-4xl mx-auto mb-12">
          <div className="grid grid-cols-4 gap-4">
            <div className="p-4 rounded-lg border border-border bg-card">
              <div className="text-2xl font-bold mb-1">12</div>
              <div className="text-sm text-muted-foreground">今日任务</div>
            </div>
            <div className="p-4 rounded-lg border border-border bg-card">
              <div className="text-2xl font-bold mb-1">85%</div>
              <div className="text-sm text-muted-foreground">完成率</div>
            </div>
            <div className="p-4 rounded-lg border border-border bg-card">
              <div className="text-2xl font-bold mb-1">156</div>
              <div className="text-sm text-muted-foreground">专注时长(分)</div>
            </div>
            <div className="p-4 rounded-lg border border-border bg-card">
              <div className="text-2xl font-bold mb-1">7</div>
              <div className="text-sm text-muted-foreground">连续天数</div>
            </div>
          </div>
        </div>

        {/* Features Grid */}
        <div className="max-w-4xl mx-auto">
          <h2 className="text-lg font-semibold mb-4">功能概览</h2>
          <div className="grid grid-cols-3 gap-4">
            {features.map((feature) => {
              const Icon = feature.icon
              return (
                <Link
                  key={feature.href}
                  href={feature.href}
                  className="group p-5 rounded-lg border border-border bg-card hover:border-border/80 transition-all"
                >
                  <div className="flex items-start gap-3 mb-2">
                    <div className="p-2 rounded-md bg-muted">
                      <Icon className="h-4 w-4" />
                    </div>
                  </div>
                  <h3 className="font-medium mb-1 group-hover:text-primary transition-colors">
                    {feature.title}
                  </h3>
                  <p className="text-sm text-muted-foreground">
                    {feature.description}
                  </p>
                </Link>
              )
            })}
          </div>
        </div>
      </div>
    </AppLayout>
  )
}