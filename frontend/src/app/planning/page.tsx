"use client"

import { useState } from "react"
import { AppLayout } from "@/components/app-layout"
import { Kanban, Plus, Check, Clock, History, RotateCcw } from "lucide-react"
import { OnboardingFlow } from "@/components/planning/onboarding-flow"
import { AdjustConfirmCard } from "@/components/planning/adjust-confirm-card"
import type { ColdStartInput, PlanAdjustment } from "@/lib/types"

export default function PlanningPage() {
  const [hasPlan, setHasPlan] = useState(false)
  const [isGenerating, setIsGenerating] = useState(false)
  const [showHistory, setShowHistory] = useState(false)

  const [stages] = useState([
    {
      name: "第一阶段：基础巩固",
      date: "2026.06.03 - 2026.07.15",
      tasks: [
        { title: "心理学基础理论复习", completed: true },
        { title: "实验心理学精读", completed: true },
        { title: "统计心理学专项训练", completed: false },
        { title: "测量心理学知识梳理", completed: false },
      ],
    },
    {
      name: "第二阶段：强化提升",
      date: "2026.07.16 - 2026.08.31",
      tasks: [
        { title: "历年真题专项突破", completed: false },
        { title: "热点话题整理", completed: false },
        { title: "答题技巧训练", completed: false },
        { title: "模拟考试", completed: false },
      ],
    },
    {
      name: "第三阶段：冲刺复习",
      date: "2026.09.01 - 2026.09.25",
      tasks: [
        { title: "错题回顾", completed: false },
        { title: "全真模拟", completed: false },
        { title: "考前心理调适", completed: false },
      ],
    },
  ])

  const [pendingAdjustments, setPendingAdjustments] = useState<PlanAdjustment[]>([
    {
      id: "adj-1",
      planId: "plan-1",
      reason: "最近学校有考试，每天只能投入2小时",
      suggestedChanges: [
        { type: "reduce_task", phaseId: "phase-1", taskId: "task-1", description: "每日背诵词汇从50个减到30个，预计时间从30分钟减到20分钟", newValue: {} },
        { type: "extend_phase", phaseId: "phase-1", description: "第一阶段延长2周（从第4周延长至第6周），确保基础打牢", newValue: {} },
      ],
      aiReasoning: "根据你近期学业压力增大的情况，建议适当减少每日词汇量并延长第一阶段周期，保证基础扎实且不至于压力过大。",
      status: "pending",
      createdAt: "2026-06-04",
    },
  ])

  const [acceptedAdjustments, setAcceptedAdjustments] = useState<PlanAdjustment[]>([])

  const handleOnboardingComplete = (input: ColdStartInput) => {
    setIsGenerating(true)
    setTimeout(() => { setIsGenerating(false); setHasPlan(true) }, 1500)
  }

  const handleAcceptAdjustment = (id: string) => {
    const adj = pendingAdjustments.find((a) => a.id === id)
    if (adj) {
      setPendingAdjustments(pendingAdjustments.filter((a) => a.id !== id))
      setAcceptedAdjustments([...acceptedAdjustments, { ...adj, status: "accepted" }])
    }
  }

  const handleRejectAdjustment = (id: string) => {
    setPendingAdjustments(pendingAdjustments.filter((a) => a.id !== id))
  }

  const handleModifyAdjustment = () => {
    alert("修改功能将在下次迭代中完善，目前你可以先忽略后重新提交调整请求")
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
              <p className="text-sm text-muted-foreground">在职备考心理学，目标 220 分</p>
            </div>
            <div className="flex items-center gap-2">
              <button onClick={() => setShowHistory(!showHistory)} className="flex items-center gap-2 px-3 py-2 rounded-md border border-border hover:bg-muted transition-colors text-sm">
                <History className="h-4 w-4" />
                <span>历史版本</span>
              </button>
              <button className="flex items-center gap-2 px-4 py-2 rounded-md border border-border hover:bg-muted transition-colors">
                <Plus className="h-4 w-4" />
                <span>调整规划</span>
              </button>
            </div>
          </div>
        </div>

        {/* 历史版本切换 */}
        {showHistory && (
          <div className="mb-6 p-4 rounded-lg border border-border bg-card">
            <h3 className="text-sm font-medium mb-3">历史版本</h3>
            <div className="space-y-2">
              {[
                { version: "v1.0", date: "2026-06-03", status: "初始版本" },
                { version: "v1.1", date: "2026-06-04", status: "当前版本（已调整）" },
              ].map((v) => (
                <div key={v.version} className={`flex items-center justify-between p-3 rounded-md cursor-pointer transition-colors ${v.status === "当前版本（已调整）" ? "bg-primary/5 border border-primary/20" : "hover:bg-muted"}`}>
                  <div className="flex items-center gap-3">
                    <RotateCcw className="h-4 w-4 text-muted-foreground" />
                    <div>
                      <p className="text-sm font-medium">{v.version}</p>
                      <p className="text-xs text-muted-foreground">{v.date}</p>
                    </div>
                  </div>
                  <span className="text-xs text-muted-foreground">{v.status}</span>
                </div>
              ))}
            </div>
          </div>
        )}

        {/* 待确认调整卡片 */}
        {pendingAdjustments.map((adj) => (
          <AdjustConfirmCard
            key={adj.id}
            adjustment={adj}
            intention={{
              tag: "时间压力",
              question: "看起来你近期学业压力增大，所以主动缩减了每日任务量，对吗？",
              details: "基于你将每日词汇从50减到30，且延长了第一阶段周期，推测你的主要意图是减轻每日负荷而非调整学习方向。",
            }}
            onAccept={handleAcceptAdjustment}
            onReject={handleRejectAdjustment}
            onModify={() => handleModifyAdjustment()}
            onIntentionConfirm={(correct) => console.log(`调整 ${adj.id} 意图：${correct}`)}
          />
        ))}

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
                <span className="text-sm text-muted-foreground">{stage.tasks.filter((t) => t.completed).length}/{stage.tasks.length} 完成</span>
              </div>
              <div className="h-1.5 rounded-full bg-muted overflow-hidden mb-4">
                <div className="h-full bg-primary transition-all" style={{ width: `${(stage.tasks.filter((t) => t.completed).length / stage.tasks.length) * 100}%` }} />
              </div>
              <div className="space-y-2">
                {stage.tasks.map((task, taskIndex) => (
                  <div key={taskIndex} className="flex items-center gap-3 p-3 rounded-md border border-border hover:bg-muted/50 transition-colors">
                    <div className={`p-1 rounded ${task.completed ? "bg-primary text-primary-foreground" : "bg-muted"}`}>
                      <Check className="h-3 w-3" />
                    </div>
                    <span className={`text-sm ${task.completed ? "text-muted-foreground line-through" : ""}`}>{task.title}</span>
                    {!task.completed && (
                      <span className="ml-auto flex items-center gap-1 text-xs text-muted-foreground">
                        <Clock className="h-3 w-3" />预计 30 分钟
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