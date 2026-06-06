"use client"

import { useEffect, useState } from "react"
import { AppLayout } from "@/components/app-layout"
import { Brain, BarChart3, TrendingUp, Target, AlertCircle, Sparkles, Check, Info, Loader2, User } from "lucide-react"
import { memoryApi, reportsApi } from "@/lib/api"
import type { ApiUserProfile, ApiDailyReport } from "@/lib/types"

/** Agent认知 Tab */
function AgentCognitionTab({ profile }: { profile: ApiUserProfile | null }) {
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
      {/* 基本信息 */}
      <div className="p-5 rounded-lg border border-border bg-card">
        <h3 className="text-sm font-medium mb-4">基本信息</h3>
        <div className="grid grid-cols-2 gap-4">
          <div>
            <p className="text-xs text-muted-foreground mb-1">目标</p>
            <p className="text-sm font-medium">{profile.goal}</p>
          </div>
          {profile.currentPhase && (
            <div>
              <p className="text-xs text-muted-foreground mb-1">当前阶段</p>
              <p className="text-sm font-medium">{profile.currentPhase}</p>
            </div>
          )}
          {profile.dailyCapacity != null && (
            <div>
              <p className="text-xs text-muted-foreground mb-1">每日可用</p>
              <p className="text-sm font-medium">{profile.dailyCapacity}h</p>
            </div>
          )}
          {profile.targetSchool && (
            <div>
              <p className="text-xs text-muted-foreground mb-1">目标院校</p>
              <p className="text-sm font-medium">{profile.targetSchool}</p>
            </div>
          )}
        </div>
      </div>

      {/* 优势标签 */}
      <div className="p-5 rounded-lg border border-border bg-card">
        <div className="flex items-center gap-2 mb-3">
          <TrendingUp className="h-4 w-4 text-green-600" />
          <h3 className="text-sm font-medium">优势标签</h3>
        </div>
        {profile.strengthTags ? (
          <div className="flex flex-wrap gap-2">
            {JSON.parse(profile.strengthTags).map((tag: any, i: number) => (
              <div key={i} className="flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-green-500/10 border border-green-500/20">
                <span className="text-sm">{tag.tag || tag}</span>
              </div>
            ))}
          </div>
        ) : (
          <p className="text-sm text-muted-foreground">暂无数据</p>
        )}
      </div>

      {/* 待加强项 */}
      <div className="p-5 rounded-lg border border-border bg-card">
        <div className="flex items-center gap-2 mb-3">
          <AlertCircle className="h-4 w-4 text-yellow-600" />
          <h3 className="text-sm font-medium">待加强项</h3>
        </div>
        {profile.weaknessTags ? (
          <div className="flex flex-wrap gap-2">
            {JSON.parse(profile.weaknessTags).map((tag: any, i: number) => (
              <div key={i} className="flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-yellow-500/10 border border-yellow-500/20">
                <span className="text-sm">{tag.tag || tag}</span>
                <button className="ml-1 text-muted-foreground hover:text-foreground" title={tag.reason || "无详情"}>
                  <Info className="h-3 w-3" />
                </button>
              </div>
            ))}
          </div>
        ) : (
          <p className="text-sm text-muted-foreground">暂无数据</p>
        )}
      </div>

      {/* 策略 */}
      {profile.strategyNotes && (
        <div className="p-5 rounded-lg border border-border bg-card">
          <div className="flex items-center gap-2 mb-3">
            <Target className="h-4 w-4 text-primary" />
            <h3 className="text-sm font-medium">核心策略</h3>
          </div>
          <p className="text-sm text-muted-foreground whitespace-pre-line">{profile.strategyNotes}</p>
        </div>
      )}

      <div className="text-xs text-muted-foreground">
        画像版本: {profile.version || "v1.0"}
        {profile.lastUpdated ? ` · 最后更新: ${new Date(profile.lastUpdated).toLocaleDateString()}` : ""}
      </div>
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

  if (loading) return <div className="flex justify-center py-16"><Loader2 className="h-6 w-6 animate-spin text-muted-foreground" /></div>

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
  const [activeTab, setActiveTab] = useState<"cognition" | "report">("cognition")
  const [profile, setProfile] = useState<ApiUserProfile | null>(null)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    (async () => {
      try {
        const res = await memoryApi.getProfile()
        if (res.code === 200 && res.data) setProfile(res.data)
      } catch { /* ignore */ } finally { setLoading(false) }
    })()
  }, [])

  return (
    <AppLayout>
      <div className="p-6">
        <div className="mb-6">
          <div className="flex items-center gap-2 mb-1">
            <User className="h-5 w-5" />
            <h1 className="text-xl font-semibold">个人中心</h1>
          </div>
          <p className="text-sm text-muted-foreground">Agent 对你的认知和数据报告</p>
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
        </div>

        {loading ? (
          <div className="flex justify-center py-20"><Loader2 className="h-8 w-8 animate-spin text-muted-foreground" /></div>
        ) : activeTab === "cognition" ? (
          <AgentCognitionTab profile={profile} />
        ) : (
          <DataReportTab />
        )}
      </div>
    </AppLayout>
  )
}