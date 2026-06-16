"use client"

import { AppLayout } from "@/components/app-layout"
import { ConversationList } from "@/components/conversation-list"
import { Send, MessageSquare, Sparkles, LoaderCircle, ThumbsUp, Edit3, ClipboardCheck, BarChart3, CheckCircle2 } from "lucide-react"
import { useEffect, useState, useRef } from "react"
import { agentApi, memoryApi, planningApi, reportsApi } from "@/lib/api"
import { useConversationStore } from "@/lib/store"

type ChatMessage = { id: number; role: "user" | "assistant"; content: string; draft?: any }

/** 规划摘要卡片（AI生成规划草案后展示，含确认/再调整按钮） */
function PlanSummaryCard({ draft, onConfirm, onAdjust, saving }: { draft: any; onConfirm: () => void; onAdjust: () => void; saving: boolean }) {
  const phases = draft?.phases || []
  const dailyHours = draft.daily_hours || draft.dailyHours
  return (
    <div className="border border-border rounded-lg p-4 bg-card mt-2 space-y-3">
      <div className="flex items-center gap-2 mb-1">
        <MessageSquare className="h-4 w-4 text-primary" />
        <span className="text-sm font-medium">规划草案</span>
        <span className="text-[10px] px-1.5 py-0.5 rounded-full bg-primary/10 text-primary">{draft.duration_weeks || "?"}周</span>
      </div>
      {draft.goal && <p className="text-xs text-muted-foreground">目标：{draft.goal}</p>}
      {dailyHours && <p className="text-xs text-muted-foreground">每日可用：{dailyHours}h</p>}
      <div className="space-y-2 max-h-48 overflow-y-auto">
        {phases.map((ph: any, i: number) => {
          const goals = ph.goals || []
          const dailyTasks = ph.daily_tasks || []
          const milestones = ph.milestones || []
          const hasNewFormat = goals.length > 0 || dailyTasks.length > 0 || milestones.length > 0
          return (
          <div key={i} className="p-2 rounded-md border border-border bg-background/50">
            <p className="text-xs font-medium">{ph.name}</p>
            {ph.description && <p className="text-[10px] text-muted-foreground mt-0.5">{ph.description}</p>}
            <p className="text-[10px] text-muted-foreground mt-0.5">第{ph.week_start}-{ph.week_end}周{(ph.daily_hours || ph.dailyHours) ? ` · ${ph.daily_hours || ph.dailyHours}h/天` : ""}</p>
            {hasNewFormat ? (
              <div className="mt-1 space-y-0.5">
                {goals.length > 0 && <p className="text-[10px] text-blue-600">📌 目标：{goals.map((g: any) => g.title + (g.target ? '→' + g.target : '')).join('、')}</p>}
                {dailyTasks.length > 0 && <p className="text-[10px] text-green-600">📋 每日：{dailyTasks.map((d: any) => d.title).join('、')}</p>}
                {milestones.length > 0 && <p className="text-[10px] text-red-600">📅 节点：{milestones.map((m: any) => (m.date || '') + ' ' + m.title).join('、')}</p>}
              </div>
            ) : (
              <p className="text-[10px] text-muted-foreground mt-0.5">{ph.tasks?.length || 0}项任务</p>
            )}
          </div>
          )
        })}
      </div>
      <div className="flex gap-2 pt-1">
        <button onClick={onConfirm} disabled={saving}
          className="flex items-center gap-1 px-3 py-1.5 rounded-md bg-primary text-primary-foreground text-xs hover:bg-primary/90 disabled:opacity-50 transition-colors">
          {saving ? <LoaderCircle className="h-3 w-3 animate-spin" /> : <ThumbsUp className="h-3 w-3" />}
          确认规划
        </button>
        <button onClick={onAdjust}
          className="flex items-center gap-1 px-3 py-1.5 rounded-md border border-border text-xs text-muted-foreground hover:bg-muted transition-colors">
          <Edit3 className="h-3 w-3" />
          再调整
        </button>
      </div>
    </div>
  )
}

export default function ChatPage() {
  const [messages, setMessages] = useState<ChatMessage[]>([])
  const [input, setInput] = useState("")
  const [sending, setSending] = useState(false)
  const [loadingHistory, setLoadingHistory] = useState(true)
  const [convLoading, setConvLoading] = useState(true)
  const [hasProfile, setHasProfile] = useState<boolean | null>(null)
  const [savingDraft, setSavingDraft] = useState(false)
  const [pendingDraft, setPendingDraft] = useState<any>(null)
  const [pendingSupplement, setPendingSupplement] = useState<{ draft: any; supplements: any[] } | null>(null)
  const [lastUpdated, setLastUpdated] = useState<string | null>(null)
  const [extractLoading, setExtractLoading] = useState(false)
  const [reportLoading, setReportLoading] = useState(false)
  const [finalizing, setFinalizing] = useState(false)
  const [dailyReviewActive, setDailyReviewActive] = useState(false)
  const [dailyReviewStep, setDailyReviewStep] = useState<"initial" | "waiting_response" | "processing" | "done" | null>(null)
  const [dailyReviewAction, setDailyReviewAction] = useState<"finalize" | "show_plan" | "user_adjust" | null>(null)
  const [dailyProcessLoading, setDailyProcessLoading] = useState(false)
  const [dailyShowAdjustInput, setDailyShowAdjustInput] = useState(false)
  const [dailyAdjustmentInput, setDailyAdjustmentInput] = useState("")
  const [dailyReportData, setDailyReportData] = useState<{ reply: string; json_data: any } | null>(null)
  const messagesEndRef = useRef<HTMLDivElement>(null)
  const nextId = useRef(1)
  const { currentId, setCurrentId, setConversations, createNewConversation } = useConversationStore()

  useEffect(() => {
    const saved = localStorage.getItem("aethel_current_conv")
    if (saved) setCurrentId(saved)
    else createNewConversation()
    loadConversationList()
  }, [])

  useEffect(() => {
    if (currentId) loadConversationMessages()
  }, [currentId])

  useEffect(() => { messagesEndRef.current?.scrollIntoView({ behavior: "smooth" }) }, [messages])

  // ⑥ pendingDraft 持久化：导航后恢复规划草案
  useEffect(() => {
    const saved = localStorage.getItem("aethel_pending_draft")
    if (saved) {
      try { setPendingDraft(JSON.parse(saved)) } catch { /* ignore corrupt data */ }
    }
  }, [])
  useEffect(() => {
    if (pendingDraft) localStorage.setItem("aethel_pending_draft", JSON.stringify(pendingDraft))
    else localStorage.removeItem("aethel_pending_draft")
  }, [pendingDraft])

  const loadConversationList = async () => {
    setConvLoading(true)
    try {
      const res = await memoryApi.getRecentConversations(20)
      if (res.data?.conversations) {
        setConversations(res.data.conversations.map((conv: any) => ({
          id: conv.conversation_id,
          title: conv.messages?.[0]?.content?.slice(0, 20) || "新对话",
          date: conv.created_at || new Date().toISOString(),
        })))
      }
    } catch { /* ignore */ }
    finally { setConvLoading(false) }
  }

  const loadConversationMessages = async () => {
    setLoadingHistory(true); setPendingDraft(null)
    nextId.current = 1
    try {
      const profileRes = await memoryApi.getProfile()
      const profileExists = profileRes.code === 200 && profileRes.data !== null
      setHasProfile(profileExists)
      if (profileExists && profileRes.data?.lastUpdated) setLastUpdated(profileRes.data.lastUpdated)

      const res = await memoryApi.getRecentConversations(20)
      const historyMessages: ChatMessage[] = []
      if (res.data?.conversations) {
        for (const conv of res.data.conversations as any[]) {
          if (conv.conversation_id === currentId) {
            for (const msg of conv.messages) historyMessages.push({ id: nextId.current++, role: msg.role, content: msg.content })
            break
          }
        }
      }
      if (historyMessages.length > 0) setMessages(historyMessages)
      else if (!profileExists) setMessages([{
        id: nextId.current++, role: "assistant",
        content: "你好！我是你的 private agent 👋\n\n看起来你还没有设定目标。你可以：\n- 一句话告诉我你的目标，我直接生成方案\n- 或者我提问你回答，我们一起完善规划\n\n试着告诉我你的想法吧！"
      }])
      else setMessages([{ id: nextId.current++, role: "assistant", content: "你好！我是你的 private agent 👋\n今天有什么我可以帮助你的吗？" }])
    } catch {
      setMessages([{ id: nextId.current++, role: "assistant", content: "你好！我是你的 private agent 👋\n今天有什么我可以帮助你的吗？" }])
      setHasProfile(false)
    } finally { setLoadingHistory(false) }
  }

  const handleSend = async (text?: string) => {
    const msg = (text || input).trim()
    if (!msg || sending) return

    // Fix: 确认规划时先await再清空，防止失败后输入丢失
    if (pendingDraft && (msg === "确认" || msg === "确认规划")) {
      try {
        await handleConfirmPlan()
        setInput("")
      } catch {
        // 失败后保留输入，用户可重试
      }
      return
    }

    setMessages(prev => [...prev, { id: nextId.current++, role: "user", content: msg }])
    setSending(true)
    try {
      const res = await agentApi.chat(msg, currentId || undefined)
      // 发送成功后清空输入框（失败后保留用户输入，避免重打全文）
      setInput("")
      if (res.data) {
        const reply = res.data.reply
        // 日报模式下不自动解析 [SAVE_PLAN]（由 process 端点通过 structured data 返回）
        let planJson: string | null = null
        if (!dailyReviewActive) {
          // 解析 [SAVE_PLAN]{...}（兼容多行JSON、带或不带 [/SAVE_PLAN]）
          // 方式1：有 [/SAVE_PLAN] 结束标签
          const tagPairMatch = reply.match(/\[SAVE_PLAN\][^\{]*(\{[\s\S]*?\})\s*\[\/SAVE_PLAN\]/)
          if (tagPairMatch) {
            planJson = tagPairMatch[1]
          } else {
            // 方式2：只有 [SAVE_PLAN] 没结束标签 → 取第一个 { 到最后一个 }
            const openIdx = reply.indexOf("[SAVE_PLAN]")
            if (openIdx !== -1) {
              const afterTag = reply.substring(openIdx + "[SAVE_PLAN]".length)
              const braceStart = afterTag.indexOf("{")
              if (braceStart !== -1) {
                const braceEnd = afterTag.lastIndexOf("}")
                if (braceEnd > braceStart) {
                  planJson = afterTag.substring(braceStart, braceEnd + 1)
                }
              }
            }
          }
        }
        if (planJson) {
          try {
            // 先替换换行和多余空格，再解析（兼容多行格式化JSON）
            const normalized = planJson.replace(/\n/g, "").replace(/\s+/g, " ").replace(/,(\s*[}\]])/g, "$1")
            const planData = JSON.parse(normalized)
            setPendingDraft(planData)
            const cleanReply = reply.replace(/\[SAVE_PLAN\][\s\S]*?(\[\/SAVE_PLAN\]|$)/, "").trim() || "规划草案已生成，请查看下方卡片确认。"
            setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: cleanReply, draft: planData }])
          } catch {
            setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: reply }])
          }
        } else {
          setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: reply }])
        }
        if (res.data.has_profile) setHasProfile(true)
        loadConversationList()
      } else {
        setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: res.message || "抱歉，我暂时无法回复。" }])
      }
    } catch (err: any) {
      console.error("[ChatError]", err?.name, err?.message, err)
      if (err?.name === "AbortError" || err?.name === "TimeoutError") {
        setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "请求超时，回复可能已保存，刷新页面查看最新消息。" }])
      } else if (err?.name === "SyntaxError") {
        setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "服务器返回了异常格式，数据已保存，刷新页面可查看最新回复。" }])
      } else if (err?.message && (err.message.includes("400") || err.message.includes("500") || err.message.includes("401"))) {
        setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: err.message }])
      } else {
        setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "网络连接失败，请检查网络后重试。" }])
      }
    } finally { setSending(false) }
  }

  const handleConfirmPlan = async () => {
    if (!pendingDraft) return
    setSavingDraft(true)
    try {
      // 第一步：检查规划是否覆盖三类，如果不齐则补齐
      const checkRes = await agentApi.checkDraft({ phases: pendingDraft.phases })
      if (checkRes.data && !checkRes.data.complete) {
        // 有不完整的维度，补齐了 → 展示补充内容让用户确认
        setPendingSupplement({
          draft: { ...pendingDraft, phases: checkRes.data.phases },
          supplements: checkRes.data.phase_checks,
        })
        setPendingDraft(null)
        setSavingDraft(false)
        return
      }

      // 第二步：三类齐全，直接保存
      await savePlan(pendingDraft)
    } catch {
      setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "网络错误，请稍后再试。" }])
    } finally { setSavingDraft(false) }
  }

  /** 确认补齐后的规划 */
  const handleConfirmSupplement = async () => {
    if (!pendingSupplement) return
    setSavingDraft(true)
    try {
      await savePlan(pendingSupplement.draft)
      setPendingSupplement(null)
    } catch {
      setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "保存失败，请稍后再试。" }])
    } finally { setSavingDraft(false) }
  }

  /** 拒绝补齐，回到调整 */
  const handleRejectSupplement = () => {
    if (!pendingSupplement) return
    setPendingDraft(pendingSupplement.draft)
    setPendingSupplement(null)
    setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "好的，你觉得哪里不合适？比如时间太多、阶段划分不合理，或者目标需要调整？" }])
  }

  /** 实际保存规划到后端 */
  const savePlan = async (draft: any) => {
    if (!draft.goal || !draft.duration_weeks || !draft.daily_hours) {
      setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "⚠️ 规划数据不完整，缺少必要字段（目标/周数/每日时长），请重新确认。" }])
      return
    }
    // 确保 daily_hours 是整数（LLM 可能返回 8.0 导致后端 Integer 解析失败）
    const safeDailyHours = Math.round(Number(draft.daily_hours))
    const res = await agentApi.generatePlan({
      goal: draft.goal,
      duration_weeks: Math.round(Number(draft.duration_weeks)),
      daily_hours: safeDailyHours,
      phases: draft.phases,
    })
    if (res.code === 200) {
      setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "✅ 规划已确认保存！可以在「我的规划」页面查看详情。\n\n个人档案已生成，可在个人中心查看和校正。" }])
      setHasProfile(true); setPendingDraft(null); loadConversationList()
    } else {
      setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "保存规划失败，请稍后再试。" }])
    }
  }

  const handleAdjustPlan = () => {
    setPendingDraft(null)
    setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "好的，你觉得哪里不合适？比如时间太多、阶段划分不合理，或者目标需要调整？" }])
  }

  /** 「确认AI规划」按钮：从对话中提取规划草案（不依赖AI输出[SAVE_PLAN]标签） */
  const handleExtractPlan = async () => {
    if (!currentId || extractLoading) return
    setExtractLoading(true)
    try {
      const res = await agentApi.extractPlan(currentId)
      if (res.code === 200 && res.data) {
        // 展示规划摘要卡片让用户确认
        const data = res.data as any
        // 如果后端返回了 camelCase 字段名，统一转成前端格式
        const draft = {
          goal: data.goal || "",
          duration_weeks: data.duration_weeks || data.durationWeeks || 12,
          daily_hours: data.daily_hours || data.dailyHours || 3,
          phases: data.phases || [],
        }
        setPendingDraft(draft)
        setMessages(prev => [...prev, {
          id: nextId.current++,
          role: "assistant" as const,
          content: "已根据对话内容生成规划草案，请确认下方规划是否合适：",
          draft,
        }])
      } else {
        setMessages(prev => [...prev, {
          id: nextId.current++,
          role: "assistant",
          content: "提取规划失败：" + (res.message || "请稍后再试"),
        }])
      }
    } catch (err: any) {
      console.error("[ExtractPlanError]", err?.name, err?.message)
      const errMsg = err?.name === "AbortError"
        ? "提取规划超时，AI生成的内容仍在对话中，可刷新后重试。"
        : "提取规划失败，请稍后再试。"
      setMessages(prev => [...prev, {
        id: nextId.current++,
        role: "assistant",
        content: errMsg,
      }])
    } finally { setExtractLoading(false) }
  }

  /** 「总结日报」按钮：AI 驱动生成日报+调整询问 */
  const handleDailyReport = async () => {
    if (reportLoading) return
    setReportLoading(true)
    setDailyReviewActive(true)
    setDailyReviewStep("waiting_response")
    setDailyReviewAction(null)
    setDailyShowAdjustInput(false)
    setDailyAdjustmentInput("")
    try {
      const res = await agentApi.dailyReview()
      if (res.code === 200 && res.data) {
        const data = res.data as any
        const reply = data.reply || "已生成日报。"
        const jsonData = data.json_data || {}

        setDailyReportData({ reply, json_data: jsonData })

        // 添加 AI 的日报消息到聊天
        setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: reply }])

        // 如果有 fallback，显示原始数据
        if (data.fallback) {
          const fb: string[] = ["（AI 洞察暂不可用，显示原始数据）"]
          if (jsonData.pomodoro_count !== undefined) fb.push(`🍅 番茄钟：${jsonData.pomodoro_count} 个（${jsonData.pomodoro_minutes}min）`)
          if (jsonData.todo_total !== undefined) fb.push(`📋 待办：${jsonData.todo_completed}/${jsonData.todo_total}`)
          setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: fb.join("\n") }])
          // fallback 时直接允许确认
          setDailyReviewStep("done")
          setDailyReviewAction("finalize")
        }
      } else {
        setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "暂无今日报告数据。" }])
        setDailyReviewActive(false)
        setDailyReviewStep(null)
      }
    } catch {
      setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "获取日报失败，请稍后再试。" }])
      setDailyReviewActive(false)
      setDailyReviewStep(null)
    } finally { setReportLoading(false) }
  }

  /** 用户选择「没有调整」 */
  const handleNoAdjustment = async () => {
    if (dailyProcessLoading) return
    setDailyProcessLoading(true)
    setDailyReviewStep("processing")
    try {
      const res = await agentApi.processDailyReview({ user_response: "没有调整，今天感觉良好" })
      if (res.code === 200 && res.data) {
        const data = res.data as any
        const reply = data.reply || ""
        const action = data.action as string

        setDailyReviewAction(action as any)

        if (reply) {
          setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: reply }])
        }

        if (action === "show_plan" && data.plan_draft) {
          // A-1: Agent报告建议调整 → 展示规划卡片
          const draft = data.plan_draft
          setPendingDraft(draft)
          setMessages(prev => [...prev, {
            id: nextId.current++, role: "assistant",
            content: "根据 Agent 报告建议，AI 生成了以下调整方案：",
            draft,
          }])
          setDailyReviewStep("waiting_response") // 等用户确认规划后再确认日报
        } else if (action === "finalize") {
          // A-2: 直接确认日报
          setDailyReviewStep("done")
          setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "📋 没有需要调整的，可以点击「确认日报」保存。" }])
        }
      }
    } catch {
      setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "处理失败，请稍后再试。" }])
      setDailyReviewStep("waiting_response")
    } finally { setDailyProcessLoading(false) }
  }

  /** 用户选择「需要调整」→ 提交调整原因 */
  const handleAdjustmentReason = async () => {
    const reason = dailyAdjustmentInput.trim()
    if (!reason || dailyProcessLoading) return
    setDailyProcessLoading(true)
    setDailyReviewStep("processing")
    setDailyShowAdjustInput(false)
    try {
      const res = await agentApi.processDailyReview({ user_response: reason })
      if (res.code === 200 && res.data) {
        const data = res.data as any
        const reply = data.reply || ""
        const action = data.action as string

        setDailyReviewAction(action as any)

        if (reply) {
          setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: reply }])
        }

        if (action === "show_plan" && data.plan_draft) {
          // B-1-a / B-1-b / B-2-a: AI 输出调整方案
          const draft = data.plan_draft
          setPendingDraft(draft)
          setMessages(prev => [...prev, {
            id: nextId.current++, role: "assistant",
            content: "AI 已评估你的调整需求，以下是调整方案：",
            draft,
          }])
          setDailyReviewStep("waiting_response") // 等用户确认规划
        } else if (action === "user_adjust") {
          // B-2-b: AI 接受用户方案
          setDailyReviewStep("done")
          setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "你的调整方案可行，可以直接修改规划。修改完成后点击「确认日报」保存。" }])
        }
      }
    } catch {
      setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "处理失败，请稍后再试。" }])
      setDailyReviewStep("waiting_response")
    } finally { setDailyProcessLoading(false) }
  }

  /** 「确认日报」按钮：执行 ⑧⑨⑩ */
  const handleFinalizeDailyReport = async () => {
    if (!dailyReportData || finalizing) return
    setFinalizing(true)
    try {
      const res = await agentApi.finalizeDailyReview({
        reply: dailyReportData.reply,
        json_data: dailyReportData.json_data,
        adjustment_summary: dailyReviewAction === "user_adjust" ? "用户自行调整" : "",
      })
      if (res.code === 200 && res.data?.saved) {
        setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "✅ 日报已保存！个人档案已更新。" }])
        setDailyReportData(null)
        setDailyReviewActive(false)
        setDailyReviewStep(null)
      } else {
        setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "保存日报失败，请稍后再试。" }])
      }
    } catch {
      setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "保存日报失败，请稍后再试。" }])
    } finally { setFinalizing(false) }
  }

  const handleNewConversation = () => { createNewConversation(); setMessages([]); setPendingDraft(null) }
  const handleSelectConversation = (id: string) => { if (id !== currentId) setCurrentId(id) }

  return (
    <AppLayout>
      <div className="h-[calc(100vh-3rem)] relative">
        <div className="h-full flex flex-col">
          <div className="flex-1 overflow-y-auto p-6">
            <div className="max-w-3xl mx-auto space-y-4">
              {loadingHistory ? (
                <div className="flex items-center justify-center py-20"><LoaderCircle className="h-6 w-6 animate-spin text-muted-foreground" /></div>
              ) : (
                messages.map((message) => (
                  <div key={message.id} className={`flex gap-3 ${message.role === "user" ? "justify-end" : "justify-start"}`}>
                    {message.role === "assistant" && (
                      <div className="flex-shrink-0 w-8 h-8 rounded-full bg-primary/10 flex items-center justify-center mt-[5px]"><Sparkles className="h-4 w-4 text-primary" /></div>
                    )}
                    <div className="max-w-[80%]">
                      <div className={`px-4 py-3 rounded-lg whitespace-pre-line ${message.role === "user" ? "bg-primary text-primary-foreground" : "bg-muted"}`}>
                        <p className="text-sm">{message.content}</p>
                      </div>
                      {message.draft && (
                        <PlanSummaryCard draft={message.draft} onConfirm={handleConfirmPlan} onAdjust={handleAdjustPlan} saving={savingDraft} />
                      )}
                    </div>
                  </div>
                ))
              )}
              <div ref={messagesEndRef} />

              {/* 补充确认卡片：AI补齐了缺失维度，需要用户确认 */}
              {pendingSupplement && (
                <div className="max-w-3xl mx-auto">
                  <div className="border border-amber-200 dark:border-amber-800 rounded-lg p-4 bg-amber-50 dark:bg-amber-950/20 mt-4 space-y-3">
                    <div className="flex items-center gap-2">
                      <Sparkles className="h-4 w-4 text-amber-600" />
                      <span className="text-sm font-medium text-amber-800 dark:text-amber-200">AI 补充了以下内容</span>
                    </div>
                    <p className="text-xs text-amber-700 dark:text-amber-300">
                      你的规划缺少部分维度的内容，AI 已自动补充。请在确认前查看：
                    </p>
                    <div className="space-y-2 max-h-48 overflow-y-auto">
                      {pendingSupplement.supplements.map((check: any, i: number) => (
                        <div key={i} className="p-2 rounded-md border border-amber-200 dark:border-amber-700 bg-white dark:bg-amber-950/40">
                          <p className="text-xs font-medium">{check.name}</p>
                          <div className="mt-1 space-y-0.5">
                            {!check.has_goals && <p className="text-[10px] text-amber-600">🆕 补充了阶段目标</p>}
                            {!check.has_daily_tasks && <p className="text-[10px] text-amber-600">🆕 补充了每日任务</p>}
                            {!check.has_milestones && <p className="text-[10px] text-amber-600">🆕 补充了重要节点</p>}
                          </div>
                        </div>
                      ))}
                    </div>
                    <div className="flex gap-2 pt-1">
                      <button onClick={handleConfirmSupplement} disabled={savingDraft}
                        className="flex items-center gap-1 px-3 py-1.5 rounded-md bg-amber-600 text-white text-xs hover:bg-amber-700 disabled:opacity-50 transition-colors">
                        {savingDraft ? <LoaderCircle className="h-3 w-3 animate-spin" /> : <ThumbsUp className="h-3 w-3" />}
                        确认补充内容并保存
                      </button>
                      <button onClick={handleRejectSupplement} disabled={savingDraft}
                        className="flex items-center gap-1 px-3 py-1.5 rounded-md border border-border text-xs text-muted-foreground hover:bg-muted transition-colors">
                        <Edit3 className="h-3 w-3" />
                        再调整
                      </button>
                    </div>
                  </div>
                </div>
              )}

              {/* 日报决策树响应面板 */}
              {dailyReviewActive && dailyReviewStep === "waiting_response" && !reportLoading && (
                <div className="max-w-3xl mx-auto mt-2">
                  {!dailyShowAdjustInput ? (
                    <div className="border border-border rounded-lg p-3 bg-card space-y-2">
                      <p className="text-xs text-muted-foreground">📋 今日日报已生成，你需要调整规划吗？</p>
                      <div className="flex gap-2">
                        <button onClick={handleNoAdjustment} disabled={dailyProcessLoading}
                          className="flex-1 px-3 py-2 rounded-md bg-green-600 text-white text-xs hover:bg-green-700 disabled:opacity-50 transition-colors">
                          {dailyProcessLoading ? <LoaderCircle className="h-3 w-3 animate-spin inline mr-1" /> : null}
                          没有调整，直接确认
                        </button>
                        <button onClick={() => setDailyShowAdjustInput(true)} disabled={dailyProcessLoading}
                          className="flex-1 px-3 py-2 rounded-md border border-border text-xs text-muted-foreground hover:bg-muted transition-colors">
                          需要调整
                        </button>
                      </div>
                    </div>
                  ) : (
                    <div className="border border-border rounded-lg p-3 bg-card space-y-2">
                      <p className="text-xs text-muted-foreground">请告诉我你想怎么调整：</p>
                      <div className="flex gap-2">
                        <input type="text" value={dailyAdjustmentInput}
                          onChange={(e) => setDailyAdjustmentInput(e.target.value)}
                          onKeyDown={(e) => e.key === "Enter" && handleAdjustmentReason()}
                          placeholder="比如：每天学习时间改为6小时..."
                          className="flex-1 px-3 py-2 rounded-md border border-input bg-background text-xs focus:outline-none focus:ring-2 focus:ring-ring" />
                        <button onClick={handleAdjustmentReason} disabled={dailyProcessLoading || !dailyAdjustmentInput.trim()}
                          className="px-3 py-2 rounded-md bg-primary text-primary-foreground text-xs hover:bg-primary/90 disabled:opacity-50 transition-colors">
                          {dailyProcessLoading ? <LoaderCircle className="h-3 w-3 animate-spin" /> : "提交"}
                        </button>
                      </div>
                      <button onClick={() => setDailyShowAdjustInput(false)}
                        className="text-[10px] text-muted-foreground hover:underline">
                        ← 返回
                      </button>
                    </div>
                  )}
                </div>
              )}
            </div>
          </div>
          <div className="p-4 pt-2 border-t border-border flex-shrink-0">
            <div className="max-w-3xl mx-auto">
              {/* 工具栏：确认AI规划 + 总结日报 */}
              <div className="flex items-center gap-2 mb-2 px-0.5">
                {pendingDraft && (
                  <span className="text-[10px] text-green-600 bg-green-50 dark:bg-green-950/30 px-1.5 py-0.5 rounded-full border border-green-200 dark:border-green-800">
                    有待确认的规划
                  </span>
                )}
                <div className="flex-1" />
                <button onClick={handleExtractPlan} disabled={!currentId || extractLoading || sending}
                  className="flex items-center gap-1 px-2.5 py-1.5 rounded-md text-xs border border-border hover:bg-muted transition-colors disabled:opacity-30 disabled:cursor-not-allowed">
                  {extractLoading ? <LoaderCircle className="h-3.5 w-3.5 animate-spin" /> : <ClipboardCheck className="h-3.5 w-3.5" />}
                  确认AI规划
                </button>
                {!dailyReviewActive && (
                  <button onClick={handleDailyReport} disabled={reportLoading || sending}
                    className="flex items-center gap-1 px-2.5 py-1.5 rounded-md text-xs border border-border hover:bg-muted transition-colors disabled:opacity-30 disabled:cursor-not-allowed">
                    {reportLoading ? <LoaderCircle className="h-3.5 w-3.5 animate-spin" /> : <BarChart3 className="h-3.5 w-3.5" />}
                    总结日报
                  </button>
                )}
                {(dailyReviewStep === "done" || dailyReviewAction === "finalize") && dailyReportData && (
                  <button onClick={handleFinalizeDailyReport} disabled={finalizing}
                    className="flex items-center gap-1 px-2.5 py-1.5 rounded-md text-xs bg-green-600 text-white hover:bg-green-700 transition-colors disabled:opacity-50">
                    {finalizing ? <LoaderCircle className="h-3.5 w-3.5 animate-spin" /> : <CheckCircle2 className="h-3.5 w-3.5" />}
                    确认日报
                  </button>
                )}
              </div>
              <div className="flex gap-2">
                <input type="text" value={input} onChange={(e) => setInput(e.target.value)} onKeyDown={(e) => e.key === "Enter" && handleSend()}
                  placeholder={hasProfile ? "输入你的问题..." : "输入你的目标，或直接提问..."} disabled={sending}
                  className="flex-1 px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring disabled:opacity-50" />
                <button onClick={() => handleSend()} disabled={sending}
                  className="px-4 py-2.5 rounded-md bg-primary text-primary-foreground hover:bg-primary/90 transition-colors disabled:opacity-50">
                  {sending ? <LoaderCircle className="h-4 w-4 animate-spin" /> : <Send className="h-4 w-4" />}
                </button>
              </div>
            </div>
          </div>
        </div>
        <ConversationList loading={convLoading} onSelect={handleSelectConversation} onNew={handleNewConversation} />
      </div>
    </AppLayout>
  )
}