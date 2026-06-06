"use client"

import { useState, useEffect } from "react"
import { AppLayout } from "@/components/app-layout"
import { Users, Brain, Heart, Zap, LoaderCircle, FileText, CheckCircle, AlertCircle, ChevronDown } from "lucide-react"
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

interface ReportItem {
  report_id: string
  agent_id: string
  report_type: string
  tactical_suggestion: string
  status: string
  created_at: string
}

export default function AgentsPage() {
  const [myAgents, setMyAgents] = useState<ApiAgent[]>([])
  const [loading, setLoading] = useState(true)
  const [reports, setReports] = useState<ReportItem[]>([])
  const [showReports, setShowReports] = useState(false)
  const [generating, setGenerating] = useState<string | null>(null)
  const [syncing, setSyncing] = useState<string | null>(null)

  useEffect(() => {
    loadAgents()
    loadReports()
  }, [])

  const loadAgents = async () => {
    try {
      const res = await agentsApi.list()
      if (res.code === 200 && res.data) setMyAgents(res.data.agents || [])
    } catch { /* ignore */ } finally { setLoading(false) }
  }

  const loadReports = async () => {
    try {
      const res = await agentsApi.getRecentReports(10)
      if (res.code === 200 && Array.isArray(res.data)) setReports(res.data)
    } catch { /* ignore */ }
  }

  const handleGenerateReport = async (agentId: string) => {
    setGenerating(agentId)
    try {
      const res = await agentsApi.generateReport(agentId, "weekly_assessment")
      if (res.code === 200) {
        alert("报告已生成！可在下方查看。")
        loadReports()
      } else alert(res.message || "生成失败")
    } catch { alert("网络错误") } finally { setGenerating(null) }
  }

  const handleSyncReport = async (reportId: string) => {
    setSyncing(reportId)
    try {
      const res = await agentsApi.syncReport(reportId)
      if (res.code === 200) {
        alert("✅ 已同步到个人中心的待加强项")
        loadReports()
      } else alert(res.message || "同步失败")
    } catch { alert("网络错误") } finally { setSyncing(null) }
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
    { icon: Brain, title: "知识教练型", description: "专业的学科辅导，提供结构化学习建议", color: "bg-blue-500/10 text-blue-600" },
    { icon: Heart, title: "心理陪伴型", description: "情绪支持与心理健康关怀", color: "bg-pink-500/10 text-pink-600" },
    { icon: Zap, title: "效率监督型", description: "督促执行，提供时间管理建议", color: "bg-orange-500/10 text-orange-600" },
  ]

  return (
    <AppLayout>
      <div className="p-6">
        <div className="mb-6">
          <div className="flex items-center gap-2 mb-1">
            <Users className="h-5 w-5" />
            <h1 className="text-xl font-semibold">{"定制 Agent"}</h1>
          </div>
          <p className="text-sm text-muted-foreground mt-1">{"创建专属助理，与规划 Agent 协同工作"}</p>
        </div>

        {loading ? (
          <div className="flex items-center justify-center py-12">
            <LoaderCircle className="h-6 w-6 animate-spin text-muted-foreground" />
          </div>
        ) : (
          <>
            <div className="mb-8">
              <h2 className="text-sm font-medium mb-3">{"我的 Agent"}</h2>
              {myAgents.length === 0 ? (
                <div className="p-8 text-center text-sm text-muted-foreground border border-border rounded-lg">
                  {"还没有创建 Agent，选择一个模板开始吧"}
                </div>
              ) : (
                <div className="grid grid-cols-3 gap-4">
                  {myAgents.map((agent) => {
                    const Icon = ROLE_ICONS[agent.role] || Users
                    return (
                      <div key={agent.agent_id} className="p-4 rounded-lg border border-border bg-card">
                        <div className="flex items-start justify-between mb-2">
                          <div className="p-2 rounded-md bg-muted"><Icon className="h-4 w-4" /></div>
                          <div className="flex items-center gap-1.5">
                            <button
                              onClick={() => handleToggleLink(agent)}
                              className={`px-2 py-0.5 rounded text-xs cursor-pointer transition-colors ${
                                agent.linked_to_main_goal ? "bg-green-500/10 text-green-600" : "bg-muted text-muted-foreground"
                              }`}
                            >
                              {agent.linked_to_main_goal ? "已关联" : "独立"}
                            </button>
                          </div>
                        </div>
                        <h3 className="font-medium mb-1">{agent.name}</h3>
                        <p className="text-xs text-muted-foreground mb-2">{agent.role}</p>
                        <button
                          onClick={() => handleGenerateReport(agent.agent_id)}
                          disabled={generating === agent.agent_id}
                          className="flex items-center gap-1 text-xs text-primary hover:text-primary/80 transition-colors disabled:opacity-50"
                        >
                          {generating === agent.agent_id
                            ? <LoaderCircle className="h-3 w-3 animate-spin" />
                            : <FileText className="h-3 w-3" />
                          }
                          生成能力报告
                        </button>
                      </div>
                    )
                  })}
                </div>
              )}
            </div>

            <div>
              <h2 className="text-sm font-medium mb-3">{"创建模板"}</h2>
              <div className="grid grid-cols-3 gap-4">
                {templates.map((t, i) => {
                  const Icon = t.icon
                  return (
                    <div
                      key={i}
                      onClick={() => handleCreate(t.title)}
                      className="p-5 rounded-lg border border-border bg-card hover:border-primary/50 hover:bg-primary/5 transition-colors cursor-pointer"
                    >
                      <div className={`p-2 rounded-md w-fit mb-3 ${t.color}`}><Icon className="h-4 w-4" /></div>
                      <h3 className="font-medium mb-1">{t.title}</h3>
                      <p className="text-sm text-muted-foreground">{t.description}</p>
                    </div>
                  )
                })}
              </div>
            </div>

            {/* ── Agent 简报列表 ── */}
            <div className="mt-8">
              <button
                onClick={() => setShowReports(!showReports)}
                className="flex items-center gap-2 text-sm font-medium mb-3 hover:text-primary transition-colors"
              >
                <FileText className="h-4 w-4" />
                能力报告
                <ChevronDown className={`h-3 w-3 transition-transform ${showReports ? "rotate-180" : ""}`} />
              </button>
              {showReports && (
                <div className="space-y-2">
                  {reports.length === 0 ? (
                    <p className="text-sm text-muted-foreground p-4 border border-border rounded-lg">
                      暂无报告。在 Agent 卡片上点击「生成能力报告」来创建。
                    </p>
                  ) : (
                    reports.map((r) => (
                      <div key={r.report_id} className="flex items-center justify-between p-3 rounded-lg border border-border bg-card">
                        <div className="flex items-center gap-2">
                          {r.status === "pending" ? (
                            <AlertCircle className="h-4 w-4 text-yellow-500" />
                          ) : (
                            <CheckCircle className="h-4 w-4 text-green-500" />
                          )}
                          <div>
                            <p className="text-sm font-medium">
                              {r.report_type === "weekly_assessment" ? "周评估" : "能力变化"}报告
                            </p>
                            <p className="text-xs text-muted-foreground">
                              {r.created_at?.substring(0, 10)} · 状态：{r.status === "pending" ? "待同步" : r.status === "synced" ? "已同步" : "已应用"}
                            </p>
                            {r.tactical_suggestion && (
                              <p className="text-xs text-muted-foreground mt-0.5">{r.tactical_suggestion}</p>
                            )}
                          </div>
                        </div>
                        {r.status === "pending" && (
                          <button
                            onClick={() => handleSyncReport(r.report_id)}
                            disabled={syncing === r.report_id}
                            className="flex items-center gap-1 px-3 py-1 rounded-md bg-primary text-primary-foreground text-xs hover:bg-primary/90 disabled:opacity-50 transition-colors"
                          >
                            {syncing === r.report_id ? "同步中..." : "同步到画像"}
                          </button>
                        )}
                      </div>
                    ))
                  )}
                </div>
              )}
            </div>
          </>
        )}
      </div>
    </AppLayout>
  )
}
