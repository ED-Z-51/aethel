"use client"

import { useState } from "react"
import { Sparkles, Zap, MessageSquare, ArrowRight, Check, LoaderCircle } from "lucide-react"
import type { ColdStartInput, SocraticStep } from "@/lib/types"

interface OnboardingFlowProps {
  onComplete: (input: ColdStartInput) => void
  isGenerating?: boolean
}

const socraticSteps: SocraticStep[] = [
  {
    question: "你的核心目标是什么？",
    hint: "例如：考研英语目标80分、3个月瘦20斤、学会Python数据分析",
    field: "goal",
    type: "text",
  },
  {
    question: "你计划用多长时间实现这个目标？",
    hint: "建议根据自己的时间安排设定合理周期",
    field: "durationWeeks",
    type: "number",
  },
  {
    question: "每天大概能投入多少时间？",
    hint: "建议从实际可用的时间出发，宁可保守一些",
    field: "dailyHours",
    type: "number",
  },
  {
    question: "你目前的基础水平怎么样？",
    hint: "描述当前水平或相关经验，帮助 AI 更精准地规划",
    field: "currentLevel",
    type: "textarea",
  },
]

export function OnboardingFlow({ onComplete, isGenerating }: OnboardingFlowProps) {
  const [path, setPath] = useState<"socratic" | "quick" | null>(null)
  const [stepIndex, setStepIndex] = useState(0)
  const [socraticInput, setSocraticInput] = useState<Partial<ColdStartInput>>({})
  const [quickInput, setQuickInput] = useState("")

  // 回到路径选择时清除输入状态
  const resetAndGoBack = () => {
    setPath(null)
    setStepIndex(0)
    setSocraticInput({})
    setQuickInput("")
  }

  const parseQuickInput = (text: string): ColdStartInput | null => {
    const weekMatch = text.match(/(\d+)\s*周/)
    const hourMatch = text.match(/(\d+)\s*小时/)
    return {
      goal: text,
      durationWeeks: weekMatch ? parseInt(weekMatch[1]) : 12,
      dailyHours: hourMatch ? parseInt(hourMatch[1]) : 3,
      currentLevel: "",
    }
  }

  const handleSocraticNext = () => {
    const field = socraticSteps[stepIndex].field
    const value = socraticInput[field]
    if (!value || (typeof value === "string" && !value.trim())) return
    if (stepIndex < socraticSteps.length - 1) {
      setStepIndex(stepIndex + 1)
    } else {
      onComplete(socraticInput as ColdStartInput)
    }
  }

  const handleQuickSubmit = () => {
    if (!quickInput.trim()) return
    const parsed = parseQuickInput(quickInput)
    if (parsed) onComplete(parsed)
  }

  if (!path) {
    return (
      <div className="p-8 max-w-2xl mx-auto">
        <div className="text-center mb-8">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-primary/10 text-primary text-sm mb-4">
            <Sparkles className="h-3 w-3" />
            <span>首次使用</span>
          </div>
          <h2 className="text-2xl font-bold mb-2">创建你的第一个规划</h2>
          <p className="text-muted-foreground">选择你喜欢的方式开始</p>
        </div>
        <div className="grid grid-cols-2 gap-4">
          <button
            onClick={() => setPath("socratic")}
            className="group p-6 rounded-lg border border-border bg-card hover:border-primary/50 hover:bg-primary/5 transition-all text-left"
          >
            <div className="p-3 rounded-lg bg-primary/10 text-primary w-fit mb-4 group-hover:scale-105 transition-transform">
              <MessageSquare className="h-6 w-6" />
            </div>
            <h3 className="font-semibold mb-2">逐步引导</h3>
            <p className="text-sm text-muted-foreground">AI 通过几个问题了解你的情况，一起制定最适合你的规划</p>
            <div className="flex items-center gap-1 mt-3 text-sm text-primary">
              <span>大约 2 分钟</span>
              <ArrowRight className="h-3 w-3" />
            </div>
          </button>
          <button
            onClick={() => setPath("quick")}
            className="group p-6 rounded-lg border border-border bg-card hover:border-primary/50 hover:bg-primary/5 transition-all text-left"
          >
            <div className="p-3 rounded-lg bg-yellow-500/10 text-yellow-600 w-fit mb-4 group-hover:scale-105 transition-transform">
              <Zap className="h-6 w-6" />
            </div>
            <h3 className="font-semibold mb-2">快速输入</h3>
            <p className="text-sm text-muted-foreground">一句话描述你的目标和时间，AI 即刻生成第一版规划</p>
            <div className="flex items-center gap-1 mt-3 text-sm text-yellow-600">
              <span>大约 10 秒</span>
              <ArrowRight className="h-3 w-3" />
            </div>
          </button>
        </div>
      </div>
    )
  }

  if (path === "socratic") {
    const step = socraticSteps[stepIndex]
    const value = (socraticInput[step.field] ?? "").toString()
    return (
      <div className="p-8 max-w-xl mx-auto">
        <div className="flex gap-1 mb-8">
          {socraticSteps.map((_, i) => (
            <div key={i} className={"flex-1 h-1 rounded-full transition-colors " + (i <= stepIndex ? "bg-primary" : "bg-muted")} />
          ))}
        </div>
        <div className="p-6 rounded-lg border border-border bg-card">
          <p className="text-xs text-muted-foreground mb-1">第 {stepIndex + 1} / {socraticSteps.length} 步</p>
          <h3 className="text-lg font-semibold mb-2">{step.question}</h3>
          <p className="text-sm text-muted-foreground mb-4">{step.hint}</p>
          {step.type === "textarea" ? (
            <textarea
              value={value}
              onChange={(e) => setSocraticInput({ ...socraticInput, [step.field]: e.target.value })}
              placeholder="输入你的情况..."
              className="w-full p-3 rounded-md border border-border bg-background text-sm resize-none h-24 focus:outline-none focus:ring-2 focus:ring-primary"
            />
          ) : (
            <input
              type={step.type}
              value={value}
              onChange={(e) => setSocraticInput({ ...socraticInput, [step.field]: step.type === "number" ? Number(e.target.value) : e.target.value })}
              placeholder="输入..."
              className="w-full p-3 rounded-md border border-border bg-background text-sm focus:outline-none focus:ring-2 focus:ring-primary"
            />
          )}
          <div className="flex justify-between mt-4">
            <div className="flex gap-2">
              {stepIndex > 0 ? (
                <button onClick={() => setStepIndex(stepIndex - 1)} className="px-3 py-1.5 text-sm text-muted-foreground hover:text-foreground transition-colors">上一步</button>
              ) : (
                <button onClick={resetAndGoBack} className="px-3 py-1.5 text-sm text-muted-foreground hover:text-foreground transition-colors">重新选择</button>
              )}
            </div>
            <button
              onClick={handleSocraticNext}
              disabled={value === "" || value === undefined || value === null || (typeof value === "string" && !value.trim()) || isGenerating}
              className="flex items-center gap-2 px-4 py-1.5 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 disabled:opacity-50 disabled:cursor-not-allowed transition-colors"
            >
              {isGenerating ? <LoaderCircle className="h-4 w-4 animate-spin" /> : stepIndex < socraticSteps.length - 1 ? "下一步" : "生成规划"}
              <ArrowRight className="h-3 w-3" />
            </button>
          </div>
        </div>
      </div>
    )
  }

  return (
    <div className="p-8 max-w-xl mx-auto">
      <div className="p-6 rounded-lg border border-border bg-card">
        <div className="flex items-center gap-2 mb-4">
          <div className="p-1.5 rounded-md bg-yellow-500/10 text-yellow-600"><Zap className="h-4 w-4" /></div>
          <h3 className="font-semibold">一句话描述你的目标</h3>
        </div>
        <textarea
          value={quickInput}
          onChange={(e) => setQuickInput(e.target.value)}
          placeholder={"例如：\"我在职备考心理学研究生，目标220分，每天最多3小时，周期12周\""}
          className="w-full p-3 rounded-md border border-border bg-background text-sm resize-none h-24 focus:outline-none focus:ring-2 focus:ring-primary mb-2"
        />
        <p className="text-xs text-muted-foreground mb-4">{"提示：建议包含目标、时间周期、每日可用时间。AI 会自动解析关键信息"}</p>
        <div className="flex justify-between">
          <button onClick={resetAndGoBack} className="px-3 py-1.5 text-sm text-muted-foreground hover:text-foreground transition-colors">重新选择</button>
          <button
            onClick={handleQuickSubmit}
            disabled={!quickInput.trim() || isGenerating}
            className="flex items-center gap-2 px-4 py-1.5 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 disabled:opacity-50 disabled:cursor-not-allowed transition-colors"
          >
            {isGenerating ? <LoaderCircle className="h-4 w-4 animate-spin" /> : "生成规划"}
            <Check className="h-3 w-3" />
          </button>
        </div>
      </div>
    </div>
  )
}
