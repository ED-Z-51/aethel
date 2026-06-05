"use client"

import { useState, useEffect } from "react"
import { AppLayout } from "@/components/app-layout"
import { Users, Plus, Brain, Heart, Zap, Loader2 } from "lucide-react"
import { agentsApi } from "@/lib/api"
import type { ApiAgent } from "@/lib/types"

const ROLE_ICONS: Record<string, typeof Brain> = {
  "知识教练型": Brain,
  "心理陪伴型": Heart,
  "效率监督型": Zap,
}

const ROLE_COLORS: Record<string, string> = {
  "知识教练型": "bg-blue-500/10 text-blue-600",
  "心理陪伴型": "bg-pink-500/10 text-pink-600",
  "效率监督型": "bg-orange-500/10 text-orange-600",
}

export default function AgentsPage() {
  const [myAgents, setMyAgents] = useState<ApiAgent[]>([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    loadAgents()
  }, [])

  const loadAgents = async () => {
    try {
      const res = await agentsApi.list()
      if (res.code === 200 && res.data) {
        setMyAgents(res.data.agents || [])
      }
    } catch {
      // 静默
    } finally {
      setLoading(false)
    }
  }

  const handleCreate = async (role: string) => {
    const name = prompt(`输入新 ${role} 的名称：`)
    if (!name?.trim()) return
    try {
      const res = await agentsApi.create({ name: name.trim(), role, linked_to_main_goal: true })
      if (res.code === 200) {
        await loadAgents()
      } else {
        alert(res.message || "创建失败")
      }
    } catch {
      alert("网络错误")
    }
  }

  const handleToggleLink = async (agent: ApiAgent) => {
    try {
      await agentsApi.setLinkStatus(agent.agent_id, !agent.linked_to_main_goal)
      await loadAgents()
    } catch {
      // 静默
    }
  }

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

  return (
    <AppLayout>
      <div className="p-6">
        <div className="mb-6">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2 mb-1">
              <Users className="h-5 w-5" />
              <h1 className="text-xl font-semibold">定制 Agent</h1>
            </div>
          </div>
          <p className="text-sm text-muted-foreground mt-1">
            创建专属助理，与规划 Agent 协同工作
          </p>
        </div>

        {/* My Agents */}
        <div className="mb-8">
          <h2 className="text-sm font-medium mb-3">我的 Agent</h2>
          {loading ? (
            <div className="flex items-center justify-center py-12">
              <Loader2 className="h-6 w-6 animate-spin text-muted-foreground" />
            </div>
          ) : myAgents.length === 0 ? (
            <div className="p-8 text-center text-sm text-muted-foreground border border-border rounded-lg">
              还没有创建 Agent，选择一个模板开始吧
            </div>
          ) : (
            <div className="grid grid-cols-3 gap-4">
              {myAgents.map((agent) => {
                const Icon = ROLE_ICONS[agent.role] || Users
                return (
                  <div
                    key={agent.agent_id}
                    className="p-4 rounded-lg border border-border bg-card"
                  >
                    <div className="flex items-start justify-between mb-2">
                      <div className="p-2 rounded-md bg-muted">
                        <Icon className="h-4 w-4" />
                      </div>
                      <button
                        onClick={() => handleToggleLink(agent)}
                        className={`px-2 py-0.5 rounded text-xs cursor-pointer transition-colors ${
                          agent.linked_to_main_goal
                            ? "bg-green-500/10 text-green-600"
                            : "bg-muted text-muted-foreground"
                        }`}
                      >
                        {agent.linked_to_main_goal ? "已关联" : "独立"}
                      </button>
                    </div>
                    <h3 className="font-medium mb-1">{agent.name}</h3>
                    <p className="text-xs text-muted-foreground">{agent.role}</p>
                    <p className="text-xs text-muted-foreground mt-1">
                      {agent.status === "active" ? "活跃" : "未激活"}
                    </p>
                  </div>
                )
              })}
            </div>
          )}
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
                  onClick={() => handleCreate(template.title)}
                  className="p-5 rounded-lg border border-border bg-card hover:border-primary/50 hover:bg-primary/5 transition-colors cursor-pointer"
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