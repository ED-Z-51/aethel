"use client"

import { useState } from "react"
import { AlertTriangle, Check, X, Sparkles, ThumbsUp, Edit3 } from "lucide-react"
import type { PlanAdjustment, IntentionSuggestion } from "@/lib/types"

interface AdjustConfirmCardProps {
  adjustment: PlanAdjustment
  intention?: IntentionSuggestion
  onAccept: (id: string) => void
  onReject: (id: string) => void
  onModify: (id: string) => void
  onIntentionConfirm: (correct: boolean) => void
}

export function AdjustConfirmCard({
  adjustment,
  intention,
  onAccept,
  onReject,
  onModify,
  onIntentionConfirm,
}: AdjustConfirmCardProps) {
  const [showIntention, setShowIntention] = useState(!!intention)
  const [intentionFeedback, setIntentionFeedback] = useState<boolean | null>(null)

  const handleIntentionResponse = (correct: boolean) => {
    setIntentionFeedback(correct)
    onIntentionConfirm(correct)
    setTimeout(() => setShowIntention(false), 1500)
  }

  const typeLabels: Record<string, string> = {
    reduce_task: "减少任务量",
    extend_phase: "延长阶段",
    add_task: "新增任务",
    reschedule: "重新排期",
    other: "其他调整",
  }

  return (
    <div className="mb-6 p-5 rounded-lg border-2 border-yellow-200 dark:border-yellow-900 bg-card">
      {/* Header */}
      <div className="flex items-start gap-3 mb-4">
        <div className="p-2 rounded-md bg-yellow-500/10 text-yellow-600 flex-shrink-0">
          <AlertTriangle className="h-5 w-5" />
        </div>
        <div className="flex-1">
          <h3 className="font-semibold mb-1">调整建议待确认</h3>
          <p className="text-sm text-muted-foreground">
            {adjustment.aiReasoning}
          </p>
        </div>
      </div>

      {/* Changes list */}
      <div className="mb-4 space-y-2">
        {adjustment.suggestedChanges.map((change, i) => (
          <div key={i} className="flex items-start gap-2 p-3 rounded-md bg-muted/50">
            <div className="p-1 rounded bg-primary/10 text-primary flex-shrink-0 mt-0.5">
              <Edit3 className="h-3 w-3" />
            </div>
            <div>
              <p className="text-xs text-muted-foreground mb-1">
                {typeLabels[change.type] || change.type}
              </p>
              <p className="text-sm">{change.description}</p>
            </div>
          </div>
        ))}
      </div>

      {/* AI Intention Verification */}
      {showIntention && intention && intentionFeedback === null && (
        <div className="mb-4 p-3 rounded-md bg-blue-500/5 border border-blue-200 dark:border-blue-900">
          <div className="flex items-start gap-2">
            <Sparkles className="h-4 w-4 text-blue-500 flex-shrink-0 mt-0.5" />
            <div className="flex-1">
              <p className="text-sm font-medium mb-1">AI 意图推测</p>
              <p className="text-sm text-muted-foreground mb-3">{intention.question}</p>
              <p className="text-xs text-muted-foreground mb-3">{intention.details}</p>
              <div className="flex gap-2">
                <button
                  onClick={() => handleIntentionResponse(true)}
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-md bg-green-500/10 text-green-600 text-sm hover:bg-green-500/20 transition-colors"
                >
                  <ThumbsUp className="h-3 w-3" />
                  是的，没错
                </button>
                <button
                  onClick={() => handleIntentionResponse(false)}
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-md bg-red-500/10 text-red-600 text-sm hover:bg-red-500/20 transition-colors"
                >
                  <X className="h-3 w-3" />
                  不太准确
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Intention feedback result */}
      {intentionFeedback !== null && (
        <div className="mb-4 p-3 rounded-md bg-green-500/5 border border-green-200 dark:border-green-900">
          <p className="text-sm text-green-600">
            {intentionFeedback
              ? "✅ 已记录你的确认，AI 将持续优化对你习惯的理解"
              : "📝 已记录你的反馈，AI 将重新分析调整原因"}
          </p>
        </div>
      )}

      {/* Action buttons */}
      <div className="flex gap-2">
        <button
          onClick={() => onAccept(adjustment.id)}
          className="flex items-center gap-1.5 px-4 py-2 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 transition-colors"
        >
          <Check className="h-4 w-4" />
          采纳建议
        </button>
        <button
          onClick={() => onModify(adjustment.id)}
          className="flex items-center gap-1.5 px-4 py-2 rounded-md border border-border text-sm hover:bg-muted transition-colors"
        >
          <Edit3 className="h-4 w-4" />
          修改
        </button>
        <button
          onClick={() => onReject(adjustment.id)}
          className="flex items-center gap-1.5 px-4 py-2 rounded-md border border-border text-sm hover:bg-muted transition-colors"
        >
          <X className="h-4 w-4" />
          忽略
        </button>
      </div>
    </div>
  )
}
