"use client"

import { AppLayout } from "@/components/app-layout"
import { Users, Plus, Brain, Heart, Zap } from "lucide-react"

export default function AgentsPage() {
  const templates = [
    {
      icon: Brain,
      title: "知识教练型",
      description: "专业的学科辅导，提供结构化学习建议",
      color: "bg-blue-500/10 text-blue-600",
    },
    {
      icon: Heart,
      title: "心理陪伴型",
      description: "情绪支持与心理健康关怀",
      color: "bg-pink-500/10 text-pink-600",
    },
    {
      icon: Zap,
      title: "效率监督型",
      description: "督促执行，提供时间管理建议",
      color: "bg-orange-500/10 text-orange-600",
    },
  ]

  const myAgents = [
    {
      id: 1,
      name: "英语阅读教练",
      role: "知识教练型",
      linked: true,
      status: "active",
    },
    {
      id: 2,
      name: "数学解题助手",
      role: "知识教练型",
      linked: true,
      status: "active",
    },
    {
      id: 3,
      name: "心理陪伴者",
      role: "心理陪伴型",
      linked: false,
      status: "active",
    },
  ]

  return (
    <AppLayout>
      <div className="p-6">
        {/* Header */}
        <div className="mb-6">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2 mb-1">
              <Users className="h-5 w-5" />
              <h1 className="text-xl font-semibold">定制 Agent</h1>
            </div>
            <button className="flex items-center gap-2 px-4 py-2 rounded-md border border-border hover:bg-muted transition-colors">
              <Plus className="h-4 w-4" />
              <span>创建 Agent</span>
            </button>
          </div>
          <p className="text-sm text-muted-foreground mt-1">
            创建专属助理，与规划 Agent 协同工作
          </p>
        </div>

        {/* My Agents */}
        <div className="mb-8">
          <h2 className="text-sm font-medium mb-3">我的 Agent</h2>
          <div className="grid grid-cols-3 gap-4">
            {myAgents.map((agent) => (
              <div
                key={agent.id}
                className="p-4 rounded-lg border border-border bg-card"
              >
                <div className="flex items-start justify-between mb-2">
                  <div className="p-2 rounded-md bg-muted">
                    <Users className="h-4 w-4" />
                  </div>
                  <div
                    className={`px-2 py-0.5 rounded text-xs ${
                      agent.linked
                        ? "bg-green-500/10 text-green-600"
                        : "bg-muted text-muted-foreground"
                    }`}
                  >
                    {agent.linked ? "已关联" : "独立"}
                  </div>
                </div>
                <h3 className="font-medium mb-1">{agent.name}</h3>
                <p className="text-xs text-muted-foreground">{agent.role}</p>
              </div>
            ))}
          </div>
        </div>

        {/* Templates */}
        <div>
          <h2 className="text-sm font-medium mb-3">创建模板</h2>
          <div className="grid grid-cols-3 gap-4">
            {templates.map((template, index) => {
              const Icon = template.icon
              return (
                <div
                  key={index}
                  className="p-5 rounded-lg border border-border bg-card hover:border-border/80 transition-colors cursor-pointer"
                >
                  <div className="flex items-start gap-3 mb-2">
                    <div className={`p-2 rounded-md ${template.color}`}>
                      <Icon className="h-4 w-4" />
                    </div>
                  </div>
                  <h3 className="font-medium mb-1">{template.title}</h3>
                  <p className="text-sm text-muted-foreground">
                    {template.description}
                  </p>
                </div>
              )
            })}
          </div>
        </div>

        {/* Info Box */}
        <div className="mt-6 p-4 rounded-lg border border-border bg-card">
          <div className="flex items-start gap-3">
            <div className="p-2 rounded-md bg-blue-500/10 text-blue-600">
              <Brain className="h-4 w-4" />
            </div>
            <div>
              <h3 className="font-medium mb-1">信息同步机制</h3>
              <p className="text-sm text-muted-foreground">
                已关联的 Agent 会定期向规划 Agent 发送结构化的能力评估简报，
                帮助规划 Agent 更好地了解你的学习状况并提供精准建议。
              </p>
            </div>
          </div>
        </div>
      </div>
    </AppLayout>
  )
}