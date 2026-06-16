"use client"

import { useEffect, useState, useCallback, useRef } from "react"
import { AppLayout } from "@/components/app-layout"
import { Brain, BarChart3, TrendingUp, Target, AlertCircle, Sparkles, Check, Info, LoaderCircle, User, X, ThumbsUp, Edit3, ThumbsDown, Download, Upload, FileText, ChevronDown, Trash2 } from "lucide-react"
import { memoryApi, reportsApi, agentsApi } from "@/lib/api"
import type { ApiUserProfile, ApiDailyReport } from "@/lib/types"

/** 置信度徽章 */
function ConfidenceBadge({ confidence }: { confidence?: string }) {
  const map: Record<string, { label: string; style: string }> = {
    high: { label: "高", style: "bg-green-500/10 text-green-600" },
    medium: { label: "中", style: "bg-yellow-500/10 text-yellow-600" },
    low: { label: "低", style: "bg-orange-500/10 text-orange-600" },
    corrected: { label: "已校正", style: "bg-blue-500/10 text-blue-600" },
  }
  const c = map[confidence?.toLowerCase() || "low"]
  return <span className={`text-[10px] px-1.5 py-0.5 rounded-full ${c.style}`}>{c.label}</span>
}

/** 校正弹窗 */
function CorrectionModal({
  tag, tagType, onClose, onCorrected, profile,
}: {
  tag: any; tagType: "strength" | "weakness"; onClose: () => void
  onCorrected: (profile: ApiUserProfile) => void; profile: ApiUserProfile
}) {
  const [action, setAction] = useState<"confirm" | "reject" | "update">("confirm")
  const [updatedTag, setUpdatedTag] = useState(tag.tag || tag)
  const [reason, setReason] = useState("")
  const [saving, setSaving] = useState(false)

  const handleSubmit = async () => {
    setSaving(true)
    try {
      const res = await memoryApi.correctTag({
        tagType,
        tagName: tag.tag || tag,
        correction: action,
        updatedTag: action === "update" ? updatedTag : undefined,
        reason: reason || undefined,
      })
      if (res.code === 200 && res.data) onCorrected(res.data)
      onClose()
    } catch { alert("校正失败，请重试") } finally { setSaving(false) }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/20" onClick={onClose}>
      <div className="w-96 p-6 rounded-xl border border-border bg-card shadow-lg" onClick={e => e.stopPropagation()}>
        <div className="flex items-center justify-between mb-4">
          <h3 className="font-semibold">校正标签</h3>
          <button onClick={onClose} className="p-1 rounded-md hover:bg-muted"><X className="h-4 w-4" /></button>
        </div>
        <p className="text-sm mb-1 text-muted-foreground">标签：<span className="font-medium text-foreground">{tag.tag || tag}</span></p>
        {tag.reason && <p className="text-xs text-muted-foreground mb-4">依据：{tag.reason}</p>}

        <div className="space-y-2 mb-4">
          {[
            { value: "confirm", icon: ThumbsUp, label: "这个标签准确", desc: "确认标签正确" },
            { value: "reject", icon: ThumbsDown, label: "不准确", desc: "这个标签不符合我的情况" },
            { value: "update", icon: Edit3, label: "修改标签", desc: "改成更准确的描述" },
          ].map((opt) => (
            <button key={opt.value} onClick={() => setAction(opt.value as any)}
              className={`w-full flex items-center gap-3 p-3 rounded-md border text-left transition-colors ${
                action === opt.value ? "border-primary bg-primary/5" : "border-border hover:bg-muted"
              }`}
            >
              <opt.icon className={`h-4 w-4 ${action === opt.value ? "text-primary" : "text-muted-foreground"}`} />
              <div>
                <p className="text-sm font-medium">{opt.label}</p>
                <p className="text-xs text-muted-foreground">{opt.desc}</p>
              </div>
            </button>
          ))}
        </div>

        {action === "update" && (
          <input type="text" value={updatedTag} onChange={e => setUpdatedTag(e.target.value)}
            className="w-full px-3 py-2 rounded-md border border-border bg-background text-sm mb-3 focus:outline-none focus:ring-1 focus:ring-primary" />
        )}
        {action === "reject" && (
          <textarea value={reason} onChange={e => setReason(e.target.value)} placeholder="说明为什么这个标签不准确..."
            className="w-full px-3 py-2 rounded-md border border-border bg-background text-sm resize-none h-16 mb-3 focus:outline-none focus:ring-1 focus:ring-primary" />
        )}

        <div className="flex justify-end gap-2">
          <button onClick={onClose} className="px-3 py-1.5 text-sm text-muted-foreground hover:text-foreground">取消</button>
          <button onClick={handleSubmit} disabled={saving}
            className="px-4 py-1.5 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 disabled:opacity-50">
            {saving ? "保存中..." : "提交校正"}
          </button>
        </div>
      </div>
    </div>
  )
}

/** 标签渲染（含置信度+校正入口） */
function TagPill({ tag, tagType, onCorrect }: { tag: any; tagType: "strength" | "weakness"; onCorrect: () => void }) {
  const isStrength = tagType === "strength"
  const tagName = tag.tag || tag
  const confidence = tag.confidence || "low"
  const detail = tag.reason || tag.source || ""

  return (
    <div className={`flex items-center gap-1.5 px-3 py-1.5 rounded-full border ${
      isStrength ? "bg-green-500/10 border-green-500/20" : "bg-yellow-500/10 border-yellow-500/20"
    }`}>
      <span className="text-sm">{tagName}</span>
      <ConfidenceBadge confidence={confidence} />
      {detail && (
        <button className="text-muted-foreground hover:text-foreground" title={detail}>
          <Info className="h-3 w-3" />
        </button>
      )}
      <button onClick={onCorrect} className="text-muted-foreground hover:text-primary ml-0.5" title="校正这个标签">
        <Edit3 className="h-3 w-3" />
      </button>
    </div>
  )
}

/** Agent认知 Tab */
function AgentCognitionTab({ profile, onCorrected }: { profile: ApiUserProfile | null; onCorrected: (p: ApiUserProfile) => void }) {
  const [correctTag, setCorrectTag] = useState<{ tag: any; tagType: "strength" | "weakness" } | null>(null)

  const parseTags = (json: string | null): any[] => {
    if (!json) return []
    try {
      const parsed = JSON.parse(json)
      return Array.isArray(parsed) ? parsed : [{ tag: json, confidence: "low" }]
    } catch { return [{ tag: json, confidence: "low" }] }
  }

  if (!profile) {
    return (
      <div className="p-6 text-center py-16">
        <Brain className="h-12 w-12 text-muted-foreground mx-auto mb-4" />
        <h3 className="font-semibold mb-2">Agent 还在了解你</h3>
        <p className="text-sm text-muted-foreground">多和私人助理聊聊吧，AI 会逐渐建立对你的认知</p>
      </div>
    )
  }

  return (
    <div className="space-y-6">
      {/* 信息包摘要 */}
      <div className="p-5 rounded-lg border border-border bg-card">
        <div className="flex items-center gap-2 mb-3">
          <Brain className="h-4 w-4 text-primary" />
          <h3 className="text-sm font-medium">AI 对你的认知</h3>
        </div>
        {profile.summary ? (
          <p className="text-sm text-muted-foreground whitespace-pre-line leading-relaxed">{profile.summary}</p>
        ) : (
          <p className="text-sm text-muted-foreground">Agent 还在了解你，多聊聊吧</p>
        )}
      </div>

      <div className="text-xs text-muted-foreground">
        画像版本: {profile.version || "v1.0"}
        {profile.lastUpdated ? ` · 最后更新: ${new Date(profile.lastUpdated).toLocaleDateString()}` : ""}
      </div>

      {/* 校正弹窗 */}
      {correctTag && (
        <CorrectionModal
          tag={correctTag.tag}
          tagType={correctTag.tagType}
          profile={profile}
          onClose={() => setCorrectTag(null)}
          onCorrected={(p) => { onCorrected(p); setCorrectTag(null) }}
        />
      )}
    </div>
  )
}

/** 日报历史 Tab */
function DailyReportHistoryTab() {
  const [reports, setReports] = useState<any[]>([])
  const [loading, setLoading] = useState(true)
  const [selectedReport, setSelectedReport] = useState<any | null>(null)

  useEffect(() => { loadReports() }, [])
  const loadReports = async () => {
    setLoading(true)
    try {
      const res = await reportsApi.getDailyHistory(30)
      if (res.code === 200 && Array.isArray(res.data)) setReports(res.data)
    } catch { /* ignore */ } finally { setLoading(false) }
  }

  const formatDate = (dateStr: string) => {
    try {
      const date = new Date(dateStr)
      const today = new Date()
      const yesterday = new Date(today)
      yesterday.setDate(yesterday.getDate() - 1)
      
      if (date.toDateString() === today.toDateString()) return "今天"
      if (date.toDateString() === yesterday.toDateString()) return "昨天"
      return date.toLocaleDateString("zh-CN", { month: "short", day: "numeric" })
    } catch {
      return dateStr
    }
  }

  const formatTime = (dateStr: string) => {
    try {
      const date = new Date(dateStr)
      return date.toLocaleTimeString("zh-CN", { hour: "2-digit", minute: "2-digit" })
    } catch {
      return ""
    }
  }

  if (loading) return <div className="flex justify-center py-16"><LoaderCircle className="h-6 w-6 animate-spin text-muted-foreground" /></div>

  return (
    <div className="space-y-4">
      {reports.length === 0 ? (
        <div className="p-8 text-center text-sm text-muted-foreground border border-border rounded-lg">
          <FileText className="h-10 w-10 mx-auto mb-3 opacity-30" />
          <p>暂无日报记录</p>
          <p className="text-xs mt-1">在聊天页面点击「总结日报」生成首份日报</p>
        </div>
      ) : (
        <div className="grid grid-cols-3 gap-4">
          {/* 日报列表 */}
          <div className="col-span-1">
            <div className="max-h-[600px] overflow-y-auto space-y-2 pr-2">
              {reports.map((r) => (
                <button
                  key={r.report_id}
                  onClick={() => setSelectedReport(r)}
                  className={`w-full text-left p-3 rounded-lg border transition-colors ${
                    selectedReport?.report_id === r.report_id
                      ? "border-primary bg-primary/5"
                      : "border-border hover:bg-muted"
                  }`}
                >
                  <div className="flex items-center justify-between mb-1">
                    <span className="text-sm font-medium">{formatDate(r.report_date)}</span>
                    {r.created_at && <span className="text-xs text-muted-foreground">{formatTime(r.created_at)}</span>}
                  </div>
                  <p className="text-xs text-muted-foreground line-clamp-2">
                    {r.ai_insight || "暂无洞察"}
                  </p>
                </button>
              ))}
            </div>
          </div>

          {/* 日报预览 */}
          <div className="col-span-2">
            {selectedReport ? (
              <div className="p-6 rounded-lg border border-border bg-card">
                <div className="flex items-center justify-between mb-4">
                  <h3 className="font-semibold">日报预览</h3>
                  <span className="text-sm text-muted-foreground">{selectedReport.report_date}</span>
                </div>

                <div className="space-y-4">
                  {/* AI洞察 */}
                  <div>
                    <p className="text-xs font-medium text-muted-foreground mb-2">AI 洞察</p>
                    <p className="text-sm leading-relaxed bg-muted/50 rounded-md p-3">
                      {selectedReport.ai_insight || "暂无洞察内容"}
                    </p>
                  </div>

                  {/* 调整摘要 */}
                  {selectedReport.adjustment_summary && (
                    <div>
                      <p className="text-xs font-medium text-muted-foreground mb-2">调整摘要</p>
                      <p className="text-sm text-primary bg-primary/5 rounded-md p-3">
                        {selectedReport.adjustment_summary}
                      </p>
                    </div>
                  )}

                  {/* 状态 */}
                  <div className="flex items-center gap-2">
                    <span className={`px-2 py-0.5 rounded text-xs ${
                      selectedReport.status === "final" 
                        ? "bg-green-500/10 text-green-600" 
                        : "bg-yellow-500/10 text-yellow-600"
                    }`}>
                      {selectedReport.status === "final" ? "已完成" : "草稿"}
                    </span>
                    {selectedReport.created_at && (
                      <span className="text-xs text-muted-foreground">
                        创建于 {formatTime(selectedReport.created_at)}
                      </span>
                    )}
                  </div>
                </div>
              </div>
            ) : (
              <div className="h-full flex items-center justify-center border border-border rounded-lg bg-muted/30">
                <div className="text-center text-sm text-muted-foreground">
                  <FileText className="h-8 w-8 mx-auto mb-2 opacity-30" />
                  <p>选择一份日报查看详情</p>
                </div>
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  )
}

/** 评估报告中心 Tab */
function EvaluationReportTab() {
  const [reports, setReports] = useState<any[]>([])
  const [loading, setLoading] = useState(true)
  const [expandedId, setExpandedId] = useState<string | null>(null)
  const [deletingId, setDeletingId] = useState<string | null>(null)

  useEffect(() => { loadReports() }, [])
  const loadReports = async () => {
    setLoading(true)
    try {
      const res = await agentsApi.getAllReports(50)
      if (res.code === 200 && Array.isArray(res.data)) setReports(res.data)
    } catch { /* ignore */ } finally { setLoading(false) }
  }

  const handleDelete = async (reportId: string) => {
    if (!confirm("确定要删除这份报告吗？此操作不可撤销。")) return
    setDeletingId(reportId)
    try {
      await agentsApi.deleteReport(reportId)
      await loadReports()
    } catch { alert("删除失败") }
    finally { setDeletingId(null) }
  }

  if (loading) return <div className="flex justify-center py-16"><LoaderCircle className="h-6 w-6 animate-spin text-muted-foreground" /></div>

  return (
    <div className="space-y-4">
      {reports.length === 0 ? (
        <div className="p-8 text-center text-sm text-muted-foreground border border-border rounded-lg">
          <FileText className="h-10 w-10 mx-auto mb-3 opacity-30" />
          <p>暂无能力报告</p>
          <p className="text-xs mt-1">在定制 Agent 页面生成报告后，点击「同步给 private agent」即可在此查看</p>
        </div>
      ) : (
        reports.map((r) => (
          <div key={r.report_id} className="rounded-lg border border-border bg-card overflow-hidden">
            <button
              onClick={() => setExpandedId(expandedId === r.report_id ? null : r.report_id)}
              className="w-full flex items-center justify-between p-4 hover:bg-muted/50 transition-colors text-left"
            >
              <div className="flex items-center gap-3">
                <div className={`p-2 rounded-md ${r.status === "synced" ? "bg-green-500/10" : "bg-yellow-500/10"}`}>
                  <FileText className={`h-4 w-4 ${r.status === "synced" ? "text-green-600" : "text-yellow-600"}`} />
                </div>
                <div>
                  <p className="text-sm font-medium">{r.agent_name} <span className="text-xs text-muted-foreground">({r.agent_role})</span></p>
                  <p className="text-xs text-muted-foreground">
                    {r.report_type === "weekly_assessment" ? "周评估" : "能力变化"}报告
                    {r.created_at && ` · ${new Date(r.created_at).toLocaleDateString()}`}
                    <span className={`ml-2 px-1.5 py-0.5 rounded text-[10px] ${r.status === "synced" ? "bg-green-500/10 text-green-600" : "bg-yellow-500/10 text-yellow-600"}`}>
                      {r.status === "synced" ? "已同步" : "待同步"}
                    </span>
                  </p>
                </div>
              </div>
              <ChevronDown className={`h-4 w-4 text-muted-foreground transition-transform ${expandedId === r.report_id ? "rotate-180" : ""}`} />
            </button>
            {expandedId === r.report_id && (
              <div className="px-4 pb-4 space-y-2 border-t border-border pt-3">
                {r.weakness_tags && (() => {
                  try {
                    const tags = JSON.parse(r.weakness_tags)
                    return (
                      <div>
                        <p className="text-xs font-medium text-muted-foreground mb-1">待加强项</p>
                        <div className="flex flex-wrap gap-1.5">
                          {tags.map((t: any, i: number) => (
                            <span key={i} className="text-xs px-2 py-0.5 rounded-full bg-yellow-500/10 text-yellow-700 dark:text-yellow-300 border border-yellow-500/20">
                              {t.tag || t}
                            </span>
                          ))}
                        </div>
                      </div>
                    )
                  } catch { return null }
                })()}
                {r.tactical_suggestion && (
                  <div>
                    <p className="text-xs font-medium text-muted-foreground mb-1">策略建议</p>
                    <p className="text-sm text-foreground bg-muted/50 rounded-md p-2">{r.tactical_suggestion}</p>
                  </div>
                )}
                {r.period_start && r.period_end && (
                  <p className="text-[10px] text-muted-foreground">
                    评估周期：{r.period_start} ~ {r.period_end}
                  </p>
                )}
                <div className="pt-1">
                  <button onClick={(e) => { e.stopPropagation(); handleDelete(r.report_id); }}
                    disabled={deletingId === r.report_id}
                    className="flex items-center gap-1 text-xs text-red-500 hover:text-red-700 transition-colors disabled:opacity-50">
                    {deletingId === r.report_id ? <LoaderCircle className="h-3 w-3 animate-spin" /> : <Trash2 className="h-3 w-3" />}
                    删除报告
                  </button>
                </div>
              </div>
            )}
          </div>
        ))
      )}
    </div>
  )
}

/** 数据报告 Tab */
function DataReportTab() {
  const [report, setReport] = useState<ApiDailyReport | null>(null)
  const [loading, setLoading] = useState(true)

  useEffect(() => { loadReport() }, [])
  const loadReport = async () => {
    setLoading(true)
    try {
      const res = await reportsApi.getDaily()
      if (res.code === 200 && res.data) setReport(res.data)
    } catch { /* ignore */ } finally { setLoading(false) }
  }

  if (loading) return <div className="flex justify-center py-16"><LoaderCircle className="h-6 w-6 animate-spin text-muted-foreground" /></div>

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-2 gap-4">
        {[
          { label: "任务完成率", value: `${Math.round((report?.stats.completion_rate ?? 0) * 100)}%` },
          { label: "专注时长", value: `${report?.stats.focus_minutes ?? 0}分钟` },
          { label: "连续天数", value: `${report?.stats.streak_days ?? 0}天` },
          { label: "建议采纳率", value: `${Math.round((report?.stats.adoption_rate ?? 0) * 100)}%` },
        ].map((stat, i) => (
          <div key={i} className="p-4 rounded-lg border border-border bg-card">
            <p className="text-xs text-muted-foreground mb-1">{stat.label}</p>
            <p className="text-xl font-bold">{stat.value}</p>
          </div>
        ))}
      </div>

      <div className="p-5 rounded-lg border border-border bg-card">
        <div className="flex items-center gap-2 mb-4">
          <Target className="h-5 w-5 text-primary" />
          <h3 className="font-semibold">AI 洞察</h3>
        </div>
        <div className="space-y-3">
          {report?.ai_insights?.strengths?.map((s, i) => (
            <div key={`s-${i}`} className="flex items-start gap-3">
              <div className="p-1.5 rounded-md bg-green-500/10 text-green-600 mt-0.5"><TrendingUp className="h-3 w-3" /></div>
              <div><p className="text-sm font-medium">{s.title}</p><p className="text-sm text-muted-foreground">{s.description}</p></div>
            </div>
          ))}
          {report?.ai_insights?.risks?.map((r, i) => (
            <div key={`r-${i}`} className="flex items-start gap-3">
              <div className="p-1.5 rounded-md bg-yellow-500/10 text-yellow-600 mt-0.5"><AlertCircle className="h-3 w-3" /></div>
              <div><p className="text-sm font-medium">{r.title}</p><p className="text-sm text-muted-foreground">{r.description}</p></div>
            </div>
          ))}
        </div>
      </div>

      <div className="p-5 rounded-lg border border-primary/20 bg-primary/5">
        <div className="flex items-center gap-2 mb-3">
          <Sparkles className="h-5 w-5 text-primary" />
          <h3 className="font-semibold">AI 建议</h3>
        </div>
        {report?.suggestions?.length ? (
          <div className="space-y-2">
            {report.suggestions.map((s, i) => (
              <div key={i} className="flex items-start gap-2 p-2">
                <div className="p-1 rounded bg-primary/10 text-primary mt-0.5"><Check className="h-3 w-3" /></div>
                <p className="text-sm">{s}</p>
              </div>
            ))}
          </div>
        ) : <p className="text-sm text-muted-foreground">暂无建议</p>}
      </div>

      <p className="text-xs text-muted-foreground">报告日期：{report?.date ?? "今日"}</p>
    </div>
  )
}

export default function ProfilePage() {
  const [activeTab, setActiveTab] = useState<"cognition" | "report" | "dailyHistory" | "evaluation">("cognition")
  const [profile, setProfile] = useState<ApiUserProfile | null>(null)
  const [loading, setLoading] = useState(true)
  const [exporting, setExporting] = useState(false)
  const [importMsg, setImportMsg] = useState<string | null>(null)
  const fileInputRef = useRef<HTMLInputElement>(null)

  const loadProfile = useCallback(async () => {
    try {
      const res = await memoryApi.getProfile()
      if (res.code === 200 && res.data) setProfile(res.data)
    } catch { /* ignore */ } finally { setLoading(false) }
  }, [])

  useEffect(() => { loadProfile() }, [loadProfile])

  const handleExport = async () => {
    setExporting(true)
    try {
      const res = await memoryApi.getInfoPackage()
      if (res.code === 200 && res.data) {
        const blob = new Blob([typeof res.data === "string" ? res.data : JSON.stringify(res.data, null, 2)], { type: "application/json" })
        const url = URL.createObjectURL(blob)
        const a = document.createElement("a")
        a.href = url; a.download = `aethel-info-package-${new Date().toISOString().split("T")[0]}.json`
        a.click()
        URL.revokeObjectURL(url)
      } else { alert("暂无画像可导出") }
    } catch { alert("导出失败") } finally { setExporting(false) }
  }

  const handleImport = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0]
    if (!file) return
    setImportMsg("导入中...")
    try {
      const text = await file.text()
      const res = await memoryApi.importInfoPackage(text)
      if (res.code === 200) {
        setImportMsg("✅ 导入成功！")
        loadProfile()
      } else { setImportMsg("❌ " + (res.message || "导入失败")) }
    } catch { setImportMsg("❌ 文件格式错误") }
    setTimeout(() => setImportMsg(null), 3000)
    if (fileInputRef.current) fileInputRef.current.value = ""
  }

  return (
    <AppLayout>
      <div className="p-6">
        <div className="mb-6">
          <div className="flex items-center justify-between mb-1">
            <div className="flex items-center gap-2">
              <User className="h-5 w-5" />
              <h1 className="text-xl font-semibold">个人中心</h1>
            </div>
            <div className="flex items-center gap-2">
              <button onClick={handleExport} disabled={exporting}
                className="flex items-center gap-1.5 px-3 py-1.5 rounded-md border border-border text-sm hover:bg-muted transition-colors disabled:opacity-50">
                <Download className="h-3.5 w-3.5" />
                {exporting ? "导出中..." : "导出信息包"}
              </button>
              <button onClick={() => fileInputRef.current?.click()}
                className="flex items-center gap-1.5 px-3 py-1.5 rounded-md border border-border text-sm hover:bg-muted transition-colors">
                <Upload className="h-3.5 w-3.5" />
                导入信息包
              </button>
              <input ref={fileInputRef} type="file" accept=".json" onChange={handleImport} className="hidden" />
            </div>
          </div>
          <p className="text-sm text-muted-foreground">Agent 对你的认知和数据报告</p>
          {importMsg && <p className="text-xs mt-1 text-primary">{importMsg}</p>}
        </div>

        <div className="flex gap-1 mb-6 p-1 rounded-lg bg-muted w-fit">
          <button
            onClick={() => setActiveTab("cognition")}
            className={`flex items-center gap-1.5 px-4 py-1.5 rounded-md text-sm transition-colors ${
              activeTab === "cognition" ? "bg-background shadow-sm font-medium" : "text-muted-foreground hover:text-foreground"
            }`}
          ><Brain className="h-4 w-4" /> Agent认知</button>
          <button
            onClick={() => setActiveTab("report")}
            className={`flex items-center gap-1.5 px-4 py-1.5 rounded-md text-sm transition-colors ${
              activeTab === "report" ? "bg-background shadow-sm font-medium" : "text-muted-foreground hover:text-foreground"
            }`}
          ><BarChart3 className="h-4 w-4" /> 数据报告</button>
          <button
            onClick={() => setActiveTab("dailyHistory")}
            className={`flex items-center gap-1.5 px-4 py-1.5 rounded-md text-sm transition-colors ${
              activeTab === "dailyHistory" ? "bg-background shadow-sm font-medium" : "text-muted-foreground hover:text-foreground"
            }`}
          ><FileText className="h-4 w-4" /> 日报历史</button>
          <button
            onClick={() => setActiveTab("evaluation")}
            className={`flex items-center gap-1.5 px-4 py-1.5 rounded-md text-sm transition-colors ${
              activeTab === "evaluation" ? "bg-background shadow-sm font-medium" : "text-muted-foreground hover:text-foreground"
            }`}
          ><FileText className="h-4 w-4" /> 评估报告中心</button>
        </div>

        {loading ? (
          <div className="flex justify-center py-20"><LoaderCircle className="h-8 w-8 animate-spin text-muted-foreground" /></div>
        ) : activeTab === "cognition" ? (
          <AgentCognitionTab profile={profile} onCorrected={(p) => setProfile(p)} />
        ) : activeTab === "report" ? (
          <DataReportTab />
        ) : activeTab === "dailyHistory" ? (
          <DailyReportHistoryTab />
        ) : (
          <EvaluationReportTab />
        )}
      </div>
    </AppLayout>
  )
}
