"use client"

import { useState, useEffect, useCallback } from "react"
import { AppLayout } from "@/components/app-layout"
import { Kanban, Plus, Check, Clock, History, RotateCcw } from "lucide-react"
import { OnboardingFlow } from "@/components/planning/onboarding-flow"
import { AdjustConfirmCard } from "@/components/planning/adjust-confirm-card"
import { agentApi, planningApi } from "@/lib/api"
import type { ColdStartInput, PlanAdjustment, IntentionSuggestion } from "@/lib/types"

interface StageDisplay {
  name: string
  date: string
  tasks: { title: string; completed: boolean; taskId: string; estimatedMinutes?: number }[]
}

export default function PlanningPage() {
  const [hasPlan, setHasPlan] = useState(false)
  const [planGoal, setPlanGoal] = useState("")
  const [planVersion, setPlanVersion] = useState("v1.0")
  const [planUpdatedAt, setPlanUpdatedAt] = useState("")
  const [stages, setStages] = useState<StageDisplay[]>([])
  const [pendingAdjustments, setPendingAdjustments] = useState<PlanAdjustment[]>([])
  const [acceptedAdjustments, setAcceptedAdjustments] = useState<PlanAdjustment[]>([])
  const [showHistory, setShowHistory] = useState(false)
  const [versionHistory, setVersionHistory] = useState<{ version: string; updated_at: string; description: string }[]>([])
  const [loading, setLoading] = useState(true)
  const [isGenerating, setIsGenerating] = useState(false)
  const [showAdjustInput, setShowAdjustInput] = useState(false)
  const [adjustReason, setAdjustReason] = useState("")
  const [adjusting, setAdjusting] = useState(false)

  // 加载当前规划
  const loadPlan = useCallback(async () => {
    try {
      const res = await planningApi.getCurrent()
      if (res.code === 200 && res.data) {
        const data = res.data as any
        setHasPlan(true)
        setPlanGoal(data.goal || "")
        setPlanVersion(data.version || "v1.0")
        setPlanUpdatedAt(data.updatedAt || "")

        // 转换 phases → stages
        const loadedStages: StageDisplay[] = (data.phases || []).map((phase: any) => ({
          name: phase.name || "",
          date: phase.startDate && phase.endDate
            ? `${formatDate(phase.startDate)} - ${formatDate(phase.endDate)}`
            : `第${phase.weekStart}-${phase.weekEnd}周`,
          tasks: (phase.tasks || []).map((task: any) => ({
            title: task.title || "",
            completed: task.completed || false,
            taskId: task.taskId || "",
            estimatedMinutes: task.estimatedMinutes,
          })),
        }))
        setStages(loadedStages)

        // 版本历史（mock 一期加载后构造）
        if (data.versionHistory) {
          setVersionHistory(data.versionHistory)
        } else {
          setVersionHistory([{ version: data.version || "v1.0", updated_at: data.updatedAt || "", description: "当前版本" }])
        }

        // 检查是否有待处理的调整
        if (data.recentAdjustments) {
          const pending: PlanAdjustment[] = data.recentAdjustments
            .filter((a: any) => a.status === "pending")
            .map((a: any) => ({
              id: a.adjustmentId || a.id,
              planId: a.planId || data.planId,
              reason: a.reason || "",
              suggestedChanges: a.suggestedChanges || [],
              aiReasoning: a.aiReasoning || "",
              intentionTag: a.intentionTag,
              intentionConfirmed: a.intentionConfirmed,
              status: a.status || "pending",
              createdAt: a.createdAt || "",
            }))
          setPendingAdjustments(pending)

          const accepted: PlanAdjustment[] = data.recentAdjustments
            .filter((a: any) => a.status === "accepted")
            .map((a: any) => ({
              id: a.adjustmentId || a.id,
              planId: a.planId || data.planId,
              reason: a.reason || "",
              suggestedChanges: a.suggestedChanges || [],
              aiReasoning: a.aiReasoning || "",
              intentionTag: a.intentionTag,
              intentionConfirmed: a.intentionConfirmed,
              status: a.status || "accepted",
              createdAt: a.createdAt || "",
            }))
          setAcceptedAdjustments(accepted)
        }
      } else {
        setHasPlan(false)
      }
    } catch {
      setHasPlan(false)
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    loadPlan()
  }, [loadPlan])

  // 冷启动完成 → 调用生成规划接口
  const handleOnboardingComplete = async (input: ColdStartInput) => {
    setIsGenerating(true)
    try {
      const res = await agentApi.generatePlan({
        goal: input.goal,
        duration_weeks: input.durationWeeks,
        daily_hours: input.dailyHours,
        current_level: input.currentLevel || undefined,
      })
      if (res.code === 200) {
        await loadPlan()
      } else {
        alert(res.message || "生成规划失败，请稍后再试")
      }
    } catch {
      alert("网络错误，请稍后再试")
    } finally {
      setIsGenerating(false)
    }
  }

  // 请求调整规划
  const handleAdjustRequest = async () => {
    if (!adjustReason.trim()) return
    setAdjusting(true)
    try {
      const res = await loadCurrentPlanId()
      if (!res) return
      const adjRes = await planningApi.adjust(res.planId, adjustReason)
      if (adjRes.code === 200 && adjRes.data) {
        const data = adjRes.data as any
        // 注意：后端返回 snake_case（Jackson SNAKE_CASE 配置）
        const newAdjustment: PlanAdjustment = {
          id: data.adjustment_id || data.adjustmentId || data.id,
          planId: data.plan_id || data.planId || "",
          reason: adjustReason,
          suggestedChanges: data.suggested_changes || data.suggestedChanges || [],
          aiReasoning: data.ai_reasoning || data.reasoning || "",
          intentionTag: data.intention?.tag || data.intention_tag,
          intentionConfirmed: undefined,
          status: "pending",
          createdAt: data.created_at || data.createdAt || new Date().toISOString(),
        }
        setPendingAdjustments((prev) => [...prev, newAdjustment])
        setAdjustReason("")
        setShowAdjustInput(false)
      } else {
        alert(adjRes.message || "生成调整建议失败")
      }
    } catch {
      alert("网络错误")
    } finally {
      setAdjusting(false)
    }
  }

  // 获取当前规划 ID（从加载的数据中获取）
  const loadCurrentPlanId = async (): Promise<{ planId: string } | null> => {
    const res = await planningApi.getCurrent()
    if (res.code === 200 && res.data) {
      return { planId: (res.data as any).plan_id || (res.data as any).planId || (res.data as any).id }
    }
    return null
  }

  // 采纳调整建议
  const handleAcceptAdjustment = async (id: string) => {
    try {
      const res = await planningApi.acceptAdjustment(id)
      if (res.code === 200) {
        const adj = pendingAdjustments.find((a) => a.id === id)
        if (adj) {
          setPendingAdjustments((prev) => prev.filter((a) => a.id !== id))
          setAcceptedAdjustments((prev) => [...prev, { ...adj, status: "accepted" }])
        }
        // 重新加载规划（版本号等已更新）
        await loadPlan()
      } else {
        alert(res.message || "采纳失败")
      }
    } catch {
      alert("网络错误")
    }
  }

  // 忽略调整建议
  const handleRejectAdjustment = async (id: string) => {
    try {
      await planningApi.rejectAdjustment(id)
      setPendingAdjustments((prev) => prev.filter((a) => a.id !== id))
    } catch {
      // 静默失败
    }
  }

  // 意图确认反馈
  const handleIntentionConfirm = async (id: string, correct: boolean) => {
    const adj = pendingAdjustments.find((a) => a.id === id)
    if (!adj) return
    try {
      await planningApi.feedbackIntention({
        adjustment_id: id,
        intention_tag: adj.intentionTag || "其他",
        confirmed: correct,
      })
    } catch {
      // 静默失败
    }
  }

  // 修改（暂不支持）
  const handleModifyAdjustment = () => {
    alert("修改功能将在下次迭代中完善，目前你可以先忽略后重新提交调整请求")
  }

  const formatDate = (dateStr: string) => {
    if (!dateStr) return ""
    const d = new Date(dateStr)
    return `${d.getFullYear()}.${String(d.getMonth() + 1).padStart(2, "0")}.${String(d.getDate()).padStart(2, "0")}`
  }

  // 加载中
  if (loading) {
    return (
      <AppLayout>
        <div className="flex items-center justify-center min-h-[60vh]">
          <div className="animate-spin h-8 w-8 border-4 border-primary border-t-transparent rounded-full" />
        </div>
      </AppLayout>
    )
  }

  // 无规划 → 冷启动引导
  if (!hasPlan) {
    return (
      <AppLayout>
        <OnboardingFlow onComplete={handleOnboardingComplete} isGenerating={isGenerating} />
      </AppLayout>
    )
  }

  // 有规划 → 规划看板
  return (
    <AppLayout>
      <div className="p-6">
        <div className="mb-6">
          <div className="flex items-center justify-between">
            <div>
              <div className="flex items-center gap-2 mb-1">
                <Kanban className="h-5 w-5" />
                <h1 className="text-xl font-semibold">智能规划</h1>
              </div>
              <p className="text-sm text-muted-foreground">{planGoal || "暂无目标"}</p>
            </div>
            <div className="flex items-center gap-2">
              <button onClick={() => setShowHistory(!showHistory)} className="flex items-center gap-2 px-3 py-2 rounded-md border border-border hover:bg-muted transition-colors text-sm">
                <History className="h-4 w-4" />
                <span>历史版本</span>
              </button>
              <button onClick={() => setShowAdjustInput(!showAdjustInput)} className="flex items-center gap-2 px-4 py-2 rounded-md border border-border hover:bg-muted transition-colors">
                <Plus className="h-4 w-4" />
                <span>调整规划</span>
              </button>
            </div>
          </div>
        </div>

        {/* 调整原因输入 */}
        {showAdjustInput && (
          <div className="mb-6 p-4 rounded-lg border border-border bg-card">
            <h3 className="text-sm font-medium mb-2">描述调整原因</h3>
            <textarea
              value={adjustReason}
              onChange={(e) => setAdjustReason(e.target.value)}
              placeholder="例如：最近学校有考试，每天只能投入2小时..."
              className="w-full p-3 rounded-md border border-border bg-background text-sm resize-none h-20 focus:outline-none focus:ring-2 focus:ring-primary mb-3"
            />
            <div className="flex justify-end gap-2">
              <button onClick={() => { setShowAdjustInput(false); setAdjustReason("") }} className="px-3 py-1.5 text-sm text-muted-foreground hover:text-foreground transition-colors">
                取消
              </button>
              <button
                onClick={handleAdjustRequest}
                disabled={!adjustReason.trim() || adjusting}
                className="flex items-center gap-2 px-4 py-1.5 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 disabled:opacity-50 transition-colors"
              >
                {adjusting ? "生成中..." : "提交"}
              </button>
            </div>
          </div>
        )}

        {/* 历史版本切换 */}
        {showHistory && versionHistory.length > 0 && (
          <div className="mb-6 p-4 rounded-lg border border-border bg-card">
            <h3 className="text-sm font-medium mb-3">历史版本</h3>
            <div className="space-y-2">
              {versionHistory.map((v, i) => (
                <div key={i} className={`flex items-center justify-between p-3 rounded-md cursor-pointer transition-colors ${i === versionHistory.length - 1 ? "bg-primary/5 border border-primary/20" : "hover:bg-muted"}`}>
                  <div className="flex items-center gap-3">
                    <RotateCcw className="h-4 w-4 text-muted-foreground" />
                    <div>
                      <p className="text-sm font-medium">{v.version}</p>
                      <p className="text-xs text-muted-foreground">{v.updated_at?.substring(0, 10)}</p>
                    </div>
                  </div>
                  <span className="text-xs text-muted-foreground">{v.description}</span>
                </div>
              ))}
            </div>
          </div>
        )}

        {/* 版本号提示 */}
        <div className="mb-4 text-xs text-muted-foreground">
          当前版本: {planVersion} {planUpdatedAt ? `· 最后更新 ${planUpdatedAt.substring(0, 10)}` : ""}
        </div>

        {/* 待确认调整卡片 */}
        {pendingAdjustments.map((adj) => {
          const intention: IntentionSuggestion | undefined = adj.intentionTag
            ? {
                tag: adj.intentionTag,
                question: `看起来你近期${adj.intentionTag === "时间压力" ? "时间压力增大" : adj.intentionTag === "进度超前" ? "进度超前" : "有所调整"}，对吗？`,
                details: adj.aiReasoning || "",
              }
            : undefined

          return (
            <AdjustConfirmCard
              key={adj.id}
              adjustment={adj}
              intention={intention}
              onAccept={handleAcceptAdjustment}
              onReject={handleRejectAdjustment}
              onModify={() => handleModifyAdjustment()}
              onIntentionConfirm={(correct) => handleIntentionConfirm(adj.id, correct)}
            />
          )
        })}

        {/* 已采纳提示 */}
        {acceptedAdjustments.length > 0 && (
          <div className="mb-6 p-4 rounded-lg border border-green-200 dark:border-green-900 bg-green-500/5">
            <div className="flex items-center gap-2 mb-1">
              <Check className="h-4 w-4 text-green-600" />
              <p className="text-sm font-medium text-green-600">调整已生效</p>
            </div>
            <p className="text-xs text-muted-foreground">已采纳 {acceptedAdjustments.length} 条调整建议，新规划已自动同步到待办清单和日历</p>
          </div>
        )}

        {/* 阶段列表 */}
        <div className="space-y-6">
          {stages.map((stage, stageIndex) => (
            <div key={stageIndex} className="p-5 rounded-lg border border-border bg-card">
              <div className="flex items-center justify-between mb-4">
                <div>
                  <h2 className="font-semibold mb-1">{stage.name}</h2>
                  <p className="text-xs text-muted-foreground">{stage.date}</p>
                </div>
                <span className="text-sm text-muted-foreground">
                  {stage.tasks.filter((t) => t.completed).length}/{stage.tasks.length} 完成
                </span>
              </div>
              <div className="h-1.5 rounded-full bg-muted overflow-hidden mb-4">
                <div
                  className="h-full bg-primary transition-all"
                  style={{ width: `${stage.tasks.length > 0 ? (stage.tasks.filter((t) => t.completed).length / stage.tasks.length) * 100 : 0}%` }}
                />
              </div>
              <div className="space-y-2">
                {stage.tasks.map((task, taskIndex) => (
                  <div key={taskIndex} className="flex items-center gap-3 p-3 rounded-md border border-border hover:bg-muted/50 transition-colors">
                    <div className={`p-1 rounded ${task.completed ? "bg-primary text-primary-foreground" : "bg-muted"}`}>
                      <Check className="h-3 w-3" />
                    </div>
                    <span className={`text-sm ${task.completed ? "text-muted-foreground line-through" : ""}`}>{task.title}</span>
                    {!task.completed && task.estimatedMinutes && (
                      <span className="ml-auto flex items-center gap-1 text-xs text-muted-foreground">
                        <Clock className="h-3 w-3" />预计 {task.estimatedMinutes} 分钟
                      </span>
                    )}
                  </div>
                ))}
              </div>
            </div>
          ))}
        </div>
      </div>
    </AppLayout>
  )
}