"use client"

import { useState, useEffect, useCallback } from "react"
import { AppLayout } from "@/components/app-layout"
import { Kanban, Plus, Check, Clock, History, RotateCcw, AlertCircle } from "lucide-react"
import { AdjustConfirmCard } from "@/components/planning/adjust-confirm-card"
import { agentApi, planningApi } from "@/lib/api"
import type { ColdStartInput, PlanAdjustment, IntentionSuggestion } from "@/lib/types"

interface StageDisplay {
  name: string
  startDate: string
  endDate: string
  progress: number
  status: "completed" | "active" | "pending"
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
  const [showAdjustInput, setShowAdjustInput] = useState(false)
  const [needAiAdvice, setNeedAiAdvice] = useState(false)
  const [adjustReason, setAdjustReason] = useState("")
  const [adjusting, setAdjusting] = useState(false)
  const [editMode, setEditMode] = useState(false)
  const [editingPhaseIndex, setEditingPhaseIndex] = useState<number | null>(null)
  const [editPhaseName, setEditPhaseName] = useState("")
  const [editPhaseStart, setEditPhaseStart] = useState("")
  const [editPhaseEnd, setEditPhaseEnd] = useState("")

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

        // 转换 phases → stages，包含状态和实时进度
        const loadedStages: StageDisplay[] = (data.phases || []).map((phase: any) => ({
          name: phase.name || "",
          startDate: phase.startDate || "",
          endDate: phase.endDate || "",
          progress: phase.progress || 0,
          status: phase.status || "pending",
          tasks: (phase.tasks || []).map((task: any) => ({
            title: task.title || "",
            completed: task.completed || false,
            taskId: task.taskId || "",
            estimatedMinutes: task.estimatedMinutes,
          })),
        }))
        setStages(loadedStages)

        if (data.versionHistory) {
          setVersionHistory(data.versionHistory)
        } else {
          setVersionHistory([{ version: data.version || "v1.0", updated_at: data.updatedAt || "", description: "当前版本" }])
        }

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

  // 冷启动 → 生成规划（从私人助理页面跳转过来时）
  const handleGeneratePlan = async (input: ColdStartInput) => {
    // 这个场景较少，保留但简化（用户通常在 chat 完成冷启动）
    try {
      await agentApi.generatePlan({
        goal: input.goal,
        duration_weeks: input.durationWeeks,
        daily_hours: input.dailyHours,
        current_level: input.currentLevel || undefined,
      })
      await loadPlan()
    } catch {
      alert("生成规划失败")
    }
  }

  // 请求调整规划
  const handleAdjustRequest = async () => {
    if (!adjustReason.trim() && needAiAdvice) return
    setAdjusting(true)
    try {
      const res = await loadCurrentPlanId()
      if (!res) return

      if (needAiAdvice) {
        // 流程一：需要 AI 建议
        const adjRes = await planningApi.adjust(res.planId, adjustReason)
        if (adjRes.code === 200 && adjRes.data) {
          const data = adjRes.data as any
          const newAdjustment: PlanAdjustment = {
            id: data.adjustmentId || data.id,
            planId: data.planId || "",
            reason: adjustReason,
            suggestedChanges: data.suggestedChanges || [],
            aiReasoning: data.reasoning || "",
            intentionTag: data.intention?.tag,
            intentionConfirmed: undefined,
            status: "pending",
            createdAt: data.createdAt || new Date().toISOString(),
          }
          setPendingAdjustments((prev) => [...prev, newAdjustment])
        } else {
          alert(adjRes.message || "生成调整建议失败")
        }
      }
      // 流程二：不需要 AI 建议 → 直接进入编辑模式（v2.0 后续迭代实现手动编辑）

      setAdjustReason("")
      setShowAdjustInput(false)
      setNeedAiAdvice(false)
    } catch {
      alert("网络错误")
    } finally {
      setAdjusting(false)
    }
  }

  const loadCurrentPlanId = async (): Promise<{ planId: string } | null> => {
    const res = await planningApi.getCurrent()
    if (res.code === 200 && res.data) {
      return { planId: (res.data as any).planId || (res.data as any).id }
    }
    return null
  }

  const handleAcceptAdjustment = async (id: string) => {
    try {
      const res = await planningApi.acceptAdjustment(id)
      if (res.code === 200) {
        const adj = pendingAdjustments.find((a) => a.id === id)
        if (adj) {
          setPendingAdjustments((prev) => prev.filter((a) => a.id !== id))
          setAcceptedAdjustments((prev) => [...prev, { ...adj, status: "accepted" }])
        }
        await loadPlan()
      } else {
        alert(res.message || "采纳失败")
      }
    } catch {
      alert("网络错误")
    }
  }

  const handleRejectAdjustment = async (id: string) => {
    try {
      await planningApi.rejectAdjustment(id)
      setPendingAdjustments((prev) => prev.filter((a) => a.id !== id))
    } catch {
      // 静默失败
    }
  }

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

  const handleModifyAdjustment = () => {
    alert("修改功能将在下次迭代中完善，目前你可以先忽略后重新提交调整请求")
  }

  const formatDate = (dateStr: string) => {
    if (!dateStr) return ""
    const d = new Date(dateStr)
    return `${d.getFullYear()}.${String(d.getMonth() + 1).padStart(2, "0")}.${String(d.getDate()).padStart(2, "0")}`
  }

  const getStatusBadge = (status: string) => {
    switch (status) {
      case "completed":
        return <span className="flex items-center gap-1 text-xs text-green-600 bg-green-500/10 px-2 py-0.5 rounded-full"><Check className="h-3 w-3" />已完成</span>
      case "active":
        return <span className="flex items-center gap-1 text-xs text-blue-600 bg-blue-500/10 px-2 py-0.5 rounded-full"><div className="w-1.5 h-1.5 rounded-full bg-blue-600 animate-pulse" />进行中</span>
      case "pending":
        return <span className="flex items-center gap-1 text-xs text-muted-foreground bg-muted px-2 py-0.5 rounded-full">待开始</span>
      default:
        return null
    }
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

  // 无规划 → 简洁提示，引导去私人助理
  if (!hasPlan) {
    return (
      <AppLayout>
        <div className="p-6">
          <div className="max-w-xl mx-auto text-center py-20">
            <Kanban className="h-12 w-12 text-muted-foreground mx-auto mb-4" />
            <h2 className="text-xl font-semibold mb-2">还没有规划</h2>
            <p className="text-sm text-muted-foreground mb-6">
              去「私人助理」和 AI 聊聊，一起制定你的第一个规划吧
            </p>
            <a
              href="/chat"
              className="inline-flex items-center gap-2 px-4 py-2 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 transition-colors"
            >
              前往私人助理
            </a>
          </div>
        </div>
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
                <h1 className="text-xl font-semibold">我的规划</h1>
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

        {/* 调整规划对话框（v2.0: checkbox + 原因） */}
        {showAdjustInput && (
          <div className="mb-6 p-4 rounded-lg border border-border bg-card">
            <h3 className="text-sm font-medium mb-3">调整规划</h3>

            {/* Checkbox：是否勾选 */}
            <label className="flex items-center gap-2 mb-3 cursor-pointer">
              <input
                type="checkbox"
                checked={needAiAdvice}
                onChange={(e) => setNeedAiAdvice(e.target.checked)}
                className="rounded border-border"
              />
              <span className="text-sm">需要 AI 调整建议</span>
            </label>

            {/* 勾选后显示原因输入框 */}
            {needAiAdvice && (
              <>
                <textarea
                  value={adjustReason}
                  onChange={(e) => setAdjustReason(e.target.value)}
                  placeholder="描述调整原因，例如：最近学校有考试，每天只能投入2小时..."
                  className="w-full p-3 rounded-md border border-border bg-background text-sm resize-none h-20 focus:outline-none focus:ring-2 focus:ring-primary mb-3"
                />
                <div className="flex justify-end gap-2">
                  <button onClick={() => { setShowAdjustInput(false); setNeedAiAdvice(false); setAdjustReason("") }} className="px-3 py-1.5 text-sm text-muted-foreground hover:text-foreground transition-colors">
                    取消
                  </button>
                  <button
                    onClick={handleAdjustRequest}
                    disabled={!adjustReason.trim() || adjusting}
                    className="flex items-center gap-2 px-4 py-1.5 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 disabled:opacity-50 transition-colors"
                  >
                    {adjusting ? "生成中..." : "提交 AI 分析"}
                  </button>
                </div>
              </>
            )}

            {/* 不勾选时显示编辑入口 */}
            {!needAiAdvice && (
              <div className="space-y-3">
                <p className="text-sm text-muted-foreground">不勾选时可直接进入编辑模式，手动修改阶段和任务。</p>
                <div className="flex justify-end gap-2">
                  <button onClick={() => { setShowAdjustInput(false); setNeedAiAdvice(false) }} className="px-3 py-1.5 text-sm text-muted-foreground hover:text-foreground transition-colors">
                    取消
                  </button>
                  <button
                    onClick={() => { setShowAdjustInput(false); setEditMode(true) }}
                    className="flex items-center gap-2 px-4 py-1.5 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 transition-colors"
                  >
                    进入编辑模式
                  </button>
                </div>
              </div>
            )}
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
          版本: {planVersion} {planUpdatedAt ? `· 最后更新 ${planUpdatedAt.substring(0, 10)}` : ""}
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
            <p className="text-xs text-muted-foreground">已采纳 {acceptedAdjustments.length} 条调整建议</p>
          </div>
        )}

        {/* 编辑模式工具栏 */}
        {editMode && (
          <div className="mb-4 p-3 rounded-lg border border-primary/20 bg-primary/5 flex items-center justify-between">
            <span className="text-sm font-medium text-primary">✏️ 编辑模式</span>
            <div className="flex items-center gap-2">
              <span className="text-xs text-muted-foreground">点击标题或任务直接修改</span>
              <button onClick={() => setEditMode(false)} className="px-3 py-1 rounded-md bg-primary text-primary-foreground text-xs hover:bg-primary/90 transition-colors">
                完成编辑
              </button>
            </div>
          </div>
        )}

        {/* 阶段列表 */}
        <div className="space-y-6">
          {stages.map((stage, stageIndex) => (
            <div key={stageIndex} className="p-5 rounded-lg border border-border bg-card">
              <div className="flex items-center justify-between mb-4">
                <div>
                  {editMode ? (
                    <div className="space-y-1">
                      <input
                        type="text"
                        value={stage.name}
                        onChange={(e) => {
                          const newStages = [...stages]
                          newStages[stageIndex] = { ...newStages[stageIndex], name: e.target.value }
                          setStages(newStages)
                        }}
                        className="font-semibold text-sm w-full px-2 py-1 rounded border border-primary/30 bg-background focus:outline-none focus:ring-1 focus:ring-primary"
                      />
                      <div className="flex gap-2">
                        <input
                          type="date"
                          value={stage.startDate || ""}
                          onChange={(e) => {
                            const newStages = [...stages]
                            newStages[stageIndex] = { ...newStages[stageIndex], startDate: e.target.value }
                            setStages(newStages)
                          }}
                          className="text-xs w-full px-1.5 py-0.5 rounded border border-border bg-background focus:outline-none"
                        />
                        <span className="text-xs text-muted-foreground self-center">~</span>
                        <input
                          type="date"
                          value={stage.endDate || ""}
                          onChange={(e) => {
                            const newStages = [...stages]
                            newStages[stageIndex] = { ...newStages[stageIndex], endDate: e.target.value }
                            setStages(newStages)
                          }}
                          className="text-xs w-full px-1.5 py-0.5 rounded border border-border bg-background focus:outline-none"
                        />
                      </div>
                    </div>
                  ) : (
                    <>
                      <h2 className="font-semibold mb-1">{stage.name}</h2>
                      <p className="text-xs text-muted-foreground">
                        {stage.startDate && stage.endDate
                          ? `${formatDate(stage.startDate)} - ${formatDate(stage.endDate)}`
                          : ""}
                      </p>
                    </>
                  )}
                </div>
                <div className="flex items-center gap-2">
                  {getStatusBadge(stage.status)}
                  <span className="text-sm text-muted-foreground">
                    {stage.tasks.filter((t) => t.completed).length}/{stage.tasks.length} 完成
                  </span>
                </div>
              </div>

              {/* 进度条 */}
              <div className="h-2 rounded-full bg-muted overflow-hidden mb-3">
                <div
                  className={`h-full transition-all ${
                    stage.status === "completed" ? "bg-green-500" :
                    stage.status === "active" ? "bg-primary" : "bg-muted-foreground/30"
                  }`}
                  style={{ width: `${Math.min(stage.progress * 100, 100)}%` }}
                />
              </div>
              <p className="text-xs text-muted-foreground mb-3">
                进度 {Math.round(stage.progress * 100)}%
              </p>

              {/* 任务列表 */}
              <div className="space-y-2">
                {stage.tasks.map((task, taskIndex) => (
                  <div key={taskIndex} className="flex items-center gap-3 p-3 rounded-md border border-border hover:bg-muted/50 transition-colors">
                    {/* 编辑模式下点击切换完成状态 */}
                    <button
                      onClick={async () => {
                        if (!editMode) return
                        try {
                          await planningApi.updateTask({ taskId: task.taskId, completed: !task.completed })
                          const newStages = [...stages]
                          const newTasks = [...newStages[stageIndex].tasks]
                          newTasks[taskIndex] = { ...newTasks[taskIndex], completed: !task.completed }
                          newStages[stageIndex] = { ...newStages[stageIndex], tasks: newTasks }
                          setStages(newStages)
                        } catch { /* ignore */ }
                      }}
                      className={`p-1 rounded transition-colors ${task.completed ? "bg-primary text-primary-foreground" : editMode ? "bg-muted hover:bg-primary/20" : "bg-muted"}`}
                    >
                      <Check className="h-3 w-3" />
                    </button>

                    {editMode ? (
                      <input
                        type="text"
                        value={task.title}
                        onChange={async (e) => {
                          const newTitle = e.target.value
                          // 本地更新
                          const newStages = [...stages]
                          const newTasks = [...newStages[stageIndex].tasks]
                          newTasks[taskIndex] = { ...newTasks[taskIndex], title: newTitle }
                          newStages[stageIndex] = { ...newStages[stageIndex], tasks: newTasks }
                          setStages(newStages)
                          // 自动保存到后端
                          try { await planningApi.updateTask({ taskId: task.taskId, title: newTitle }) } catch { /* ignore */ }
                        }}
                        className="flex-1 text-sm px-2 py-1 rounded border border-primary/30 bg-background focus:outline-none focus:ring-1 focus:ring-primary"
                      />
                    ) : (
                      <span className={`text-sm flex-1 ${task.completed ? "text-muted-foreground line-through" : ""}`}>{task.title}</span>
                    )}

                    {!task.completed && task.estimatedMinutes && !editMode && (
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