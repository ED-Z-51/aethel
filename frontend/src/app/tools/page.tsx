"use client"

import { AppLayout } from "@/components/app-layout"
import { Clock, CheckSquare, Calendar } from "lucide-react"
import Link from "next/link"

export default function ToolsPage() {
  const tools = [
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
  ]

  return (
    <AppLayout>
      <div className="p-6">
        <h1 className="text-xl font-semibold mb-2">执行工具箱</h1>
        <p className="text-sm text-muted-foreground mb-6">规划 Agent 的执行助手</p>

        <div className="grid grid-cols-3 gap-4">
          {tools.map((tool) => {
            const Icon = tool.icon
            return (
              <Link
                key={tool.href}
                href={tool.href}
                className="group p-5 rounded-lg border border-border bg-card hover:border-border/80 transition-all"
              >
                <div className="p-2 rounded-md bg-muted w-fit mb-3">
                  <Icon className="h-5 w-5" />
                </div>
                <h3 className="font-medium mb-1 group-hover:text-primary transition-colors">
                  {tool.title}
                </h3>
                <p className="text-sm text-muted-foreground">
                  {tool.description}
                </p>
              </Link>
            )
          })}
        </div>
      </div>
    </AppLayout>
  )
}