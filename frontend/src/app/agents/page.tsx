"use client"

import { useState, useEffect } from "react"
import { AppLayout } from "@/components/app-layout"
import { Users, Brain, Heart, Zap, User, LoaderCircle, FileText, CheckCircle, AlertCircle, ChevronDown, X, Info, MessageSquare } from "lucide-react"
import { agentsApi } from "@/lib/api"
import type { ApiAgent } from "@/lib/types"
import Link from "next/link"

const ROLE_ICONS: Record<string, typeof Brain> = {
  "知识教练型": Brain,
  "心理陪伴型": Heart,
  "效率监督型": Zap,
  "自定义": User,
}

const ROLE_COLORS: Record<string, string> = {
  "知识教练型": "bg-blue-500/10 text-blue-600",
  "心理陪伴型": "bg-pink-500/10 text-pink-600",
  "效率监督型": "bg-orange-500/10 text-orange-600",
  "自定义": "bg-purple-500/10 text-purple-600",
}

interface ReportItem {
  report_id: string
  agent_id: string
  report_type: string
  tactical_suggestion: string
  status: string
  created_at: string
}

/** 编辑定制 Agent 的模态弹窗 */
function EditAgentModal({
  agent,
  onClose,
  onUpdated,
}: {
  agent: ApiAgent
  onClose: () => void
  onUpdated: () => void
}) {
  const [name, setName] = useState(agent.name || "")
  const [description, setDescription] = useState(agent.description || "")
  const [linked, setLinked] = useState(agent.linked_to_main_goal)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState("")

  const Icon = ROLE_ICONS[agent.role] || Users
  const color = ROLE_COLORS[agent.role] || "bg-muted text-muted-foreground"

  const handleSave = async () => {
    if (!name.trim()) { setError("名称不能为空"); return }
    setSaving(true); setError("")
    try {
      const res = await agentsApi.update(agent.agent_id, {
        name: name.trim(),
        description: description.trim() || undefined,
        linked_to_main_goal: linked,
      })
      if (res.code === 200) { onUpdated(); onClose() }
      else setError(res.message || "更新失败")
    } catch { setError("网络错误") }
    finally { setSaving(false) }
  }

  return (
    <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center" onClick={onClose}>
      <div className="bg-background rounded-xl border border-border shadow-xl w-full max-w-md mx-4 overflow-hidden" onClick={(e) => e.stopPropagation()}>
        <div className="flex items-center justify-between p-4 border-b border-border">
          <div className="flex items-center gap-2">
            <div className={`p-1.5 rounded-md ${color}`}><Icon className="h-4 w-4" /></div>
            <span className="font-medium">编辑 {agent.name}</span>
          </div>
          <button onClick={onClose} className="p-1 rounded-md hover:bg-muted text-muted-foreground transition-colors"><X className="h-4 w-4" /></button>
        </div>
        <div className="p-4 space-y-4">
          <div>
            <label className="text-sm font-medium mb-1.5 block">Agent 名称 <span className="text-destructive">*</span></label>
            <input value={name} onChange={(e) => setName(e.target.value)} className="w-full px-3 py-2 rounded-lg border border-border bg-background text-sm focus:outline-none focus:ring-1 focus:ring-primary" />
          </div>
          <div>
            <label className="text-sm font-medium mb-1.5 block">描述（可选）</label>
            <textarea value={description} onChange={(e) => setDescription(e.target.value)} rows={3} className="w-full px-3 py-2 rounded-lg border border-border bg-background text-sm focus:outline-none focus:ring-1 focus:ring-primary resize-none" />
          </div>
          <div className="flex items-center justify-between p-3 rounded-lg border border-border bg-card">
            <span className="text-sm">关联主目标</span>
            <button onClick={() => setLinked(!linked)} className={`relative w-10 h-5 rounded-full transition-colors ${linked ? "bg-emerald-500" : "bg-input"}`}>
              <span className={`absolute top-0.5 w-4 h-4 rounded-full bg-background border border-border shadow-sm transition-all ${linked ? "left-[22px]" : "left-0.5"}`} />
            </button>
          </div>
          {error && <p className="text-xs text-destructive">{error}</p>}
        </div>
        <div className="flex items-center justify-end gap-2 p-4 border-t border-border">
          <button onClick={onClose} className="px-4 py-2 rounded-lg text-sm text-muted-foreground hover:bg-muted transition-colors">取消</button>
          <button onClick={handleSave} disabled={saving || !name.trim()} className="flex items-center gap-1.5 px-4 py-2 rounded-lg bg-primary text-primary-foreground text-sm hover:bg-primary/90 disabled:opacity-50 transition-colors">
            {saving ? <LoaderCircle className="h-4 w-4 animate-spin" /> : null}保存
          </button>
        </div>
      </div>
    </div>
  )
}

/** 创建定制 Agent 的模态弹窗 */
function CreateAgentModal({
  templateRole,
  onClose,
  onCreated,
}: {
  templateRole: string
  onClose: () => void
  onCreated: () => void
}) {
  const [name, setName] = useState("")
  const [description, setDescription] = useState("")
  const [linked, setLinked] = useState(true)
  const [creating, setCreating] = useState(false)
  const [error, setError] = useState("")
  const [showTooltip, setShowTooltip] = useState(false)

  const Icon = ROLE_ICONS[templateRole] || Users
  const color = ROLE_COLORS[templateRole] || "bg-muted text-muted-foreground"

  const handleCreate = async () => {
    if (!name.trim()) { setError("请输入 Agent 名称"); return }
    setCreating(true)
    setError("")
    try {
      const res = await agentsApi.create({
                name: name.trim(),
                role: templateRole,
                description: description.trim() || undefined,
                linked_to_main_goal: linked,
              })
      if (res.code === 200) {
        onCreated()
        onClose()
      } else {
        setError(res.message || "创建失败")
      }
    } catch {
      setError("网络错误")
    } finally {
      setCreating(false)
    }
  }

  return (
    <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center" onClick={onClose}>
      <div
        className="bg-background rounded-xl border border-border shadow-xl w-full max-w-md mx-4 overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        {/* 头部 */}
        <div className="flex items-center justify-between p-4 border-b border-border">
          <div className="flex items-center gap-2">
            <div className={`p-1.5 rounded-md ${color}`}><Icon className="h-4 w-4" /></div>
            <span className="font-medium">创建 {templateRole}</span>
          </div>
          <button onClick={onClose} className="p-1 rounded-md hover:bg-muted text-muted-foreground transition-colors">
            <X className="h-4 w-4" />
          </button>
        </div>

        {/* 表单 */}
        <div className="p-4 space-y-4">
          {/* Agent 名称 */}
          <div>
            <label className="text-sm font-medium mb-1.5 block">
              Agent 名称 <span className="text-destructive">*</span>
            </label>
            <input
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder={templateRole === "自定义" ? "给自定义 Agent 起个名字..." : `给我的 ${templateRole} 起个名字...`}
              autoFocus
              className="w-full px-3 py-2 rounded-lg border border-border bg-background text-sm placeholder:text-muted-foreground focus:outline-none focus:ring-1 focus:ring-primary"
            />
          </div>

          {/* 描述 */}
          <div>
            <label className="text-sm font-medium mb-1.5 block">描述（可选）</label>
            <textarea
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder={templateRole === "自定义" ? "输入这个 Agent 的完整角色定义和行为方式，它完全按你描述的来工作..." : `描述这个 ${templateRole} 的专长和定位...`}
              rows={3}
              className="w-full px-3 py-2 rounded-lg border border-border bg-background text-sm placeholder:text-muted-foreground focus:outline-none focus:ring-1 focus:ring-primary resize-none"
            />
          </div>

          {/* 关联主目标 */}
          <div className="flex items-center justify-between p-3 rounded-lg border border-border bg-card">
            <div className="flex items-center gap-2">
              <span className="text-sm">关联主目标</span>
              <div className="relative">
                <Info
                  className="h-3.5 w-3.5 text-muted-foreground cursor-help"
                  onMouseEnter={() => setShowTooltip(true)}
                  onMouseLeave={() => setShowTooltip(false)}
                />
                {showTooltip && (
                  <div className="absolute bottom-full mb-2 w-64 p-2.5 rounded-lg bg-popover border border-border shadow-lg text-xs text-popover-foreground z-10" style={{ left: "20px" }}>
                    开启后，此 Agent 会基于与你的对话评估你的能力状况，生成结构化能力简报，并同步到规划 Agent，协助调整整体学习策略。
                    <div className="absolute top-full left-6 border-4 border-transparent border-t-popover" />
                  </div>
                )}
              </div>
            </div>
            <button
              onClick={() => setLinked(!linked)}
              className={`relative w-10 h-5 rounded-full transition-colors ${linked ? "bg-emerald-500" : "bg-input"}`}
            >
              <span className={`absolute top-0.5 w-4 h-4 rounded-full bg-background border border-border shadow-sm transition-all ${linked ? "left-[22px]" : "left-0.5"}`} />
            </button>
          </div>

          {error && <p className="text-xs text-destructive">{error}</p>}
        </div>

        {/* 底部按钮 */}
        <div className="flex items-center justify-end gap-2 p-4 border-t border-border">
          <button onClick={onClose} className="px-4 py-2 rounded-lg text-sm text-muted-foreground hover:bg-muted transition-colors">
            取消
          </button>
          <button
            onClick={handleCreate}
            disabled={creating || !name.trim()}
            className="flex items-center gap-1.5 px-4 py-2 rounded-lg bg-primary text-primary-foreground text-sm hover:bg-primary/90 disabled:opacity-50 transition-colors"
          >
            {creating ? <LoaderCircle className="h-4 w-4 animate-spin" /> : null}
            创建 Agent
          </button>
        </div>
      </div>
    </div>
  )
}

export default function AgentsPage() {
  const [myAgents, setMyAgents] = useState<ApiAgent[]>([])
  const [loading, setLoading] = useState(true)
  const [reports, setReports] = useState<ReportItem[]>([])
  const [showReports, setShowReports] = useState(false)
  const [generating, setGenerating] = useState<string | null>(null)
  const [syncing, setSyncing] = useState<string | null>(null)
  const [creatingRole, setCreatingRole] = useState<string | null>(null)
  const [editingAgent, setEditingAgent] = useState<ApiAgent | null>(null)
  const [deletingAgent, setDeletingAgent] = useState<ApiAgent | null>(null)
  const [deleting, setDeleting] = useState(false)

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
        alert("✅ 已同步给 private agent，可在个人中心「评估报告中心」查看")
        loadReports()
      } else alert(res.message || "同步失败")
    } catch { alert("网络错误") } finally { setSyncing(null) }
  }

  const handleToggleLink = async (agent: ApiAgent) => {
    try {
      await agentsApi.setLinkStatus(agent.agent_id, !agent.linked_to_main_goal)
      await loadAgents()
    } catch {
      // 静默
    }
  }

  const handleDelete = async (agent: ApiAgent) => {
    setDeleting(true)
    try {
      await agentsApi.delete(agent.agent_id)
      setDeletingAgent(null)
      await loadAgents()
    } catch {
      alert("删除失败")
    } finally { setDeleting(false) }
  }

  const templates = [
    { icon: Brain, title: "知识教练型", description: "专业的学科辅导，提供结构化学习建议", color: "bg-blue-500/10 text-blue-600" },
    { icon: Heart, title: "心理陪伴型", description: "情绪支持与心理健康关怀", color: "bg-pink-500/10 text-pink-600" },
    { icon: Zap, title: "效率监督型", description: "督促执行，提供时间管理建议", color: "bg-orange-500/10 text-orange-600" },
    { icon: User, title: "自定义", description: "完全由你自己定义角色的行为方式", color: "bg-purple-500/10 text-purple-600" },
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
                      <div key={agent.agent_id} className="p-4 rounded-lg border border-border bg-card hover:border-primary/30 transition-colors relative group">
                        <div className="flex items-start justify-between mb-2">
                          <div className="p-2 rounded-md bg-muted"><Icon className="h-4 w-4" /></div>
                          <div className="flex items-center gap-1">
                            {/* 编辑（悬停显示） */}
                            <button
                              onClick={() => setEditingAgent(agent)}
                              className="opacity-0 group-hover:opacity-100 p-1 rounded-md hover:bg-muted text-muted-foreground hover:text-foreground transition-all"
                              title="编辑"
                            >
                              <svg className="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                            </button>
                            {/* 删除（悬停显示） */}
                            <button
                              onClick={() => setDeletingAgent(agent)}
                              className="opacity-0 group-hover:opacity-100 p-1 rounded-md hover:bg-red-50 dark:hover:bg-red-950/30 text-muted-foreground hover:text-red-600 transition-all"
                              title="删除"
                            >
                              <svg className="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M3 6h18"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                            </button>
                          </div>
                        </div>
                        <h3 className="font-medium mb-1">{agent.name}</h3>
                        <p className="text-xs text-muted-foreground mb-1">{agent.role}</p>
                        {agent.description && (
                          <p className="text-[10px] text-muted-foreground/60 mb-2 line-clamp-2">{agent.description}</p>
                        )}
                        <div className="flex items-center gap-2">
                          <Link
                            href={`/agents/${agent.agent_id}`}
                            className="flex items-center gap-1 text-xs text-primary hover:text-primary/80 transition-colors"
                          >
                            <MessageSquare className="h-3 w-3" />
                            对话
                          </Link>
                          <span className="text-muted-foreground/30">|</span>
                          {agent.linked_to_main_goal && (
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
                          )}
                        </div>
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
                      onClick={() => setCreatingRole(t.title)}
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
                            {syncing === r.report_id ? "同步中..." : "同步给 private agent"}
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

      {/* 创建弹窗 */}
      {creatingRole && (
        <CreateAgentModal
          templateRole={creatingRole}
          onClose={() => setCreatingRole(null)}
          onCreated={() => loadAgents()}
        />
      )}

      {/* 编辑弹窗 */}
      {editingAgent && (
        <EditAgentModal
          agent={editingAgent}
          onClose={() => setEditingAgent(null)}
          onUpdated={() => { setEditingAgent(null); loadAgents() }}
        />
      )}

      {/* 删除确认 */}
      {deletingAgent && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center" onClick={() => !deleting && setDeletingAgent(null)}>
          <div className="bg-background rounded-xl border border-border shadow-xl w-full max-w-sm mx-4 p-6" onClick={(e) => e.stopPropagation()}>
            <h3 className="font-medium mb-2">删除 Agent</h3>
            <p className="text-sm text-muted-foreground mb-1">确定要删除「{deletingAgent.name}」吗？</p>
            <p className="text-xs text-muted-foreground/60 mb-4">此操作不可撤销，与该 Agent 的对话历史也将丢失。</p>
            <div className="flex items-center justify-end gap-2">
              <button onClick={() => setDeletingAgent(null)} disabled={deleting} className="px-4 py-2 rounded-lg text-sm text-muted-foreground hover:bg-muted transition-colors disabled:opacity-50">取消</button>
              <button onClick={() => handleDelete(deletingAgent)} disabled={deleting} className="flex items-center gap-1.5 px-4 py-2 rounded-lg bg-red-600 text-white text-sm hover:bg-red-700 disabled:opacity-50 transition-colors">
                {deleting ? <LoaderCircle className="h-4 w-4 animate-spin" /> : null}删除
              </button>
            </div>
          </div>
        </div>
      )}
    </AppLayout>
  )
}
