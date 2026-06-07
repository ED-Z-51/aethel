"use client"

import { AppLayout } from "@/components/app-layout"
import { ConversationList } from "@/components/conversation-list"
import { Send, MessageSquare, Sparkles, LoaderCircle, Zap, Check, ThumbsUp, Edit3 } from "lucide-react"
import { useEffect, useState, useRef } from "react"
import { agentApi, memoryApi } from "@/lib/api"
import { useConversationStore } from "@/lib/store"

type ChatMessage = { id: number; role: "user" | "assistant"; content: string; draft?: any }

/** 冷启动卡片：快速启动输入 */
function QuickStartCard({ onSubmit, isGenerating, onBack }: { onSubmit: (text: string) => void; isGenerating: boolean; onBack: () => void }) {
  const [text, setText] = useState("")
  return (
    <div className="border border-border rounded-lg p-4 bg-card mt-2">
      <div className="flex items-center gap-2 mb-2">
        <Zap className="h-4 w-4 text-yellow-600" />
        <span className="text-sm font-medium">快速描述你的目标</span>
      </div>
      <textarea value={text} onChange={(e) => setText(e.target.value)}
        placeholder='例如："在职备考心理学研究生，目标220分，每天最多3小时，周期12周"'
        className="w-full p-2.5 rounded-md border border-border bg-background text-sm resize-none h-20 focus:outline-none focus:ring-2 focus:ring-primary mb-2" />
      <div className="flex items-center justify-between">
        <button onClick={onBack} className="flex items-center gap-1 px-2.5 py-1.5 rounded-md text-xs text-muted-foreground hover:bg-muted transition-colors">← 返回重新选择</button>
        <button onClick={() => onSubmit(text)} disabled={!text.trim() || isGenerating}
          className="flex items-center gap-1.5 px-3 py-1.5 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 disabled:opacity-50 transition-colors">
          {isGenerating ? <LoaderCircle className="h-3 w-3 animate-spin" /> : <Zap className="h-3 w-3" />}
          生成规划草案
        </button>
      </div>
    </div>
  )
}

/** 冷启动选择卡片 */
function ColdStartChoice({ onQuick, onSocratic }: { onQuick: () => void; onSocratic: () => void }) {
  return (
    <div className="grid grid-cols-1 gap-3 mt-2">
      <button onClick={onQuick} className="flex items-start gap-3 p-4 rounded-lg border border-border bg-card hover:border-primary/50 hover:bg-primary/5 transition-all text-left">
        <div className="p-2 rounded-lg bg-yellow-500/10 text-yellow-600"><Zap className="h-5 w-5" /></div>
        <div><p className="text-sm font-medium mb-1">⚡ 快速启动</p><p className="text-xs text-muted-foreground">一句话告诉我你的目标，我直接生成方案</p></div>
      </button>
      <button onClick={onSocratic} className="flex items-start gap-3 p-4 rounded-lg border border-border bg-card hover:border-primary/50 hover:bg-primary/5 transition-all text-left">
        <div className="p-2 rounded-lg bg-primary/10 text-primary"><MessageSquare className="h-5 w-5" /></div>
        <div><p className="text-sm font-medium mb-1">💬 一步步聊聊</p><p className="text-xs text-muted-foreground">我提问你回答，我们一起完善规划</p></div>
      </button>
    </div>
  )
}

/** 规划摘要卡片（快速启动后展示，含确认/再调整按钮） */
function PlanSummaryCard({ draft, onConfirm, onAdjust, saving }: { draft: any; onConfirm: () => void; onAdjust: () => void; saving: boolean }) {
  const phases = draft?.phases || []
  return (
    <div className="border border-border rounded-lg p-4 bg-card mt-2 space-y-3">
      <div className="flex items-center gap-2 mb-1">
        <MessageSquare className="h-4 w-4 text-primary" />
        <span className="text-sm font-medium">规划草案</span>
        <span className="text-[10px] px-1.5 py-0.5 rounded-full bg-primary/10 text-primary">{draft.duration_weeks || '?'}周</span>
      </div>
      {draft.goal && <p className="text-xs text-muted-foreground">目标：{draft.goal}</p>}
      {draft.daily_hours && <p className="text-xs text-muted-foreground">每日可用：{draft.daily_hours}h</p>}
      <div className="space-y-2 max-h-48 overflow-y-auto">
        {phases.map((ph: any, i: number) => (
          <div key={i} className="p-2 rounded-md border border-border bg-background/50">
            <p className="text-xs font-medium">{ph.name}</p>
            {ph.description && <p className="text-[10px] text-muted-foreground mt-0.5">{ph.description}</p>}
            <p className="text-[10px] text-muted-foreground mt-0.5">第{ph.week_start}-{ph.week_end}周 · {ph.tasks?.length || 0}项任务</p>
          </div>
        ))}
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
  const [showQuickInput, setShowQuickInput] = useState(false)
  const [showSocraticReply, setShowSocraticReply] = useState(false)
  const [isGenerating, setIsGenerating] = useState(false)
  const [savingDraft, setSavingDraft] = useState(false)
  const [pendingDraft, setPendingDraft] = useState<any>(null)
  const [lastUpdated, setLastUpdated] = useState<string | null>(null)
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
    setLoadingHistory(true); setShowQuickInput(false); setShowSocraticReply(false); setPendingDraft(null)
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
      else if (!profileExists) setMessages([{ id: nextId.current++, role: "assistant", content: "你好！我是你的 private agent 👋\n\n看起来你还没有设定目标。你想怎么开始？" }])
      else setMessages([{ id: nextId.current++, role: "assistant", content: "你好！我是你的 private agent 👋\n今天有什么我可以帮助你的吗？" }])
    } catch {
      setMessages([{ id: nextId.current++, role: "assistant", content: "你好！我是你的 private agent 👋\n今天有什么我可以帮助你的吗？" }])
      setHasProfile(false)
    } finally { setLoadingHistory(false) }
  }

  const handleSend = async (text?: string) => {
    const msg = (text || input).trim()
    if (!msg || sending) return
    setMessages(prev => [...prev, { id: nextId.current++, role: "user", content: msg }])
    setInput(""); setSending(true)
    try {
      const res = await agentApi.chat(msg, currentId || undefined)
      if (res.data) {
        const reply = res.data.reply
        // 检测是否包含 [SAVE_PLAN] 标记
        const saveMatch = reply.match(/\[SAVE_PLAN\]([\s\S]*?)\[\/SAVE_PLAN\]/)
        if (saveMatch) {
          try {
            const planData = JSON.parse(saveMatch[1])
            setPendingDraft(planData)
            // 去掉标记，只保留文本
            const cleanReply = reply.replace(/\[SAVE_PLAN\][\s\S]*?\[\/SAVE_PLAN\]/, "").trim()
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
    } catch {
      setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "网络连接失败，请检查网络后重试。" }])
    } finally { setSending(false) }
  }

  // 快速启动：生成规划草案（不保存），展示摘要卡片
  const handleQuickDraft = async (text: string) => {
    setIsGenerating(true)
    const weekMatch = text.match(/(\d+)\s*周/); const hourMatch = text.match(/(\d+)\s*小时/)
    try {
      const res = await agentApi.generatePlanDraft({
        goal: text, duration_weeks: weekMatch ? parseInt(weekMatch[1]) : 12,
        daily_hours: hourMatch ? parseInt(hourMatch[1]) : 3,
      })
      if (res.code === 200 && res.data) {
        setPendingDraft(res.data)
        setMessages(prev => [...prev, {
          id: nextId.current++, role: "assistant", content: "这是根据你的目标生成的初步规划，你看看合不合适：", draft: res.data
        }])
      } else {
        setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "生成规划失败，请稍后再试。" }])
      }
    } catch {
      setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "网络错误，请稍后再试。" }])
    } finally { setIsGenerating(false); setShowQuickInput(false) }
  }

  // 用户确认规划 → 真正保存到数据库（传完整 phases，后端直接保存不重新生成）
  const handleConfirmPlan = async () => {
    if (!pendingDraft) return
    setSavingDraft(true)
    try {
      const res = await agentApi.generatePlan({
        goal: pendingDraft.goal || "学习规划",
        duration_weeks: pendingDraft.duration_weeks || 12,
        daily_hours: pendingDraft.daily_hours || 3,
        phases: pendingDraft.phases,
      })
      if (res.code === 200) {
        setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "✅ 规划已确认保存！可以在「我的规划」页面查看详情。\n\n个人档案已生成，可在个人中心查看和校正。" }])
        setHasProfile(true); setPendingDraft(null); loadConversationList()
      } else {
        setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "保存规划失败，请稍后再试。" }])
      }
    } catch {
      setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "网络错误，请稍后再试。" }])
    } finally { setSavingDraft(false) }
  }

  // 用户选择再调整 → 继续对话
  const handleAdjustPlan = () => {
    setPendingDraft(null)
    setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "好的，你觉得哪里不合适？比如时间太多、阶段划分不合理，或者目标需要调整？" }])
  }

  const handleNewConversation = () => { createNewConversation(); setMessages([]); setShowQuickInput(false); setShowSocraticReply(false); setPendingDraft(null) }
  const handleSelectConversation = (id: string) => { if (id !== currentId) setCurrentId(id) }

  return (
    <AppLayout>
      <div className="h-[calc(100vh-3rem)] flex">
        <div className="flex-1 flex flex-col min-w-0">
          <div className="px-6 py-4 border-b border-border flex-shrink-0">
            <div className="flex items-center gap-2">
              <MessageSquare className="h-5 w-5" />
              <h1 className="font-semibold">private agent</h1>
              {hasProfile && lastUpdated && <span className="text-[10px] px-2 py-0.5 rounded-full bg-primary/10 text-primary ml-2">续接 · {new Date(lastUpdated).toLocaleDateString()}</span>}
            </div>
            <p className="text-sm text-muted-foreground mt-1">有记忆、会成长的 AI 学习伙伴</p>
          </div>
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
                      {/* 规划摘要卡片 */}
                      {message.draft && (
                        <PlanSummaryCard draft={message.draft} onConfirm={handleConfirmPlan} onAdjust={handleAdjustPlan} saving={savingDraft} />
                      )}
                      {/* 冷启动选择卡片 */}
                      {message.role === "assistant" && !hasProfile && !message.draft && messages.filter(m => m.role === "assistant").length >= 1 && !showQuickInput && (
                        <>
                          {!showSocraticReply && <ColdStartChoice onQuick={() => setShowQuickInput(true)} onSocratic={() => { setShowSocraticReply(true); setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "好的！那我们一步步来。\n\n首先，你的核心目标是什么？\n\n例如：考研英语目标80分、3个月瘦20斤、学会Python数据分析" }]) }} />}
                          {showSocraticReply && <div className="mt-1"><button onClick={() => setShowSocraticReply(false)} className="flex items-center gap-1 text-xs text-muted-foreground hover:text-foreground transition-colors">← 返回重新选择启动方式</button></div>}
                        </>
                      )}
                      {message.role === "assistant" && showQuickInput && <QuickStartCard onSubmit={handleQuickDraft} isGenerating={isGenerating} onBack={() => setShowQuickInput(false)} />}
                    </div>
                  </div>
                ))
              )}
              <div ref={messagesEndRef} />
            </div>
          </div>
          <div className="p-4 border-t border-border flex-shrink-0">
            <div className="max-w-3xl mx-auto">
              <div className="flex gap-2">
                <input type="text" value={input} onChange={(e) => setInput(e.target.value)} onKeyDown={(e) => e.key === "Enter" && handleSend()}
                  placeholder={hasProfile ? "输入你的问题..." : "先通过上方卡片创建规划，或直接提问..."} disabled={sending}
                  className="flex-1 px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring disabled:opacity-50" />
                <button onClick={() => handleSend()} disabled={sending}
                  className="px-4 py-2.5 rounded-md bg-primary text-primary-foreground hover:bg-primary/90 transition-colors disabled:opacity-50">
                  {sending ? <LoaderCircle className="h-4 w-4 animate-spin" /> : <Send className="h-4 w-4" />}
                </button>
              </div>
            </div>
          </div>
        </div>
        <div className="relative flex-shrink-0">
          <ConversationList loading={convLoading} onSelect={handleSelectConversation} onNew={handleNewConversation} />
        </div>
      </div>
    </AppLayout>
  )
}
