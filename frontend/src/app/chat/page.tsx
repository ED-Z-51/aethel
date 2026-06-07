"use client"

import { AppLayout } from "@/components/app-layout"
import { Send, MessageSquare, Sparkles, LoaderCircle, Zap, Check } from "lucide-react"
import { useEffect, useState, useRef } from "react"
import { agentApi, memoryApi, planningApi } from "@/lib/api"

type ChatMessage = { id: number; role: "user" | "assistant"; content: string; isCard?: boolean }

/** 冷启动卡片：快速启动输入 */
function QuickStartCard({ onSubmit, isGenerating, onBack }: { onSubmit: (text: string) => void; isGenerating: boolean; onBack: () => void }) {
  const [text, setText] = useState("")
  return (
    <div className="border border-border rounded-lg p-4 bg-card mt-2">
      <div className="flex items-center gap-2 mb-2">
        <Zap className="h-4 w-4 text-yellow-600" />
        <span className="text-sm font-medium">快速描述你的目标</span>
      </div>
      <textarea
        value={text}
        onChange={(e) => setText(e.target.value)}
        placeholder='例如："在职备考心理学研究生，目标220分，每天最多3小时，周期12周"'
        className="w-full p-2.5 rounded-md border border-border bg-background text-sm resize-none h-20 focus:outline-none focus:ring-2 focus:ring-primary mb-2"
      />
      <div className="flex items-center justify-between">
        <button
          onClick={onBack}
          className="flex items-center gap-1 px-2.5 py-1.5 rounded-md text-xs text-muted-foreground hover:bg-muted transition-colors"
        >
          ← 返回重新选择
        </button>
        <button
          onClick={() => onSubmit(text)}
          disabled={!text.trim() || isGenerating}
          className="flex items-center gap-1.5 px-3 py-1.5 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 disabled:opacity-50 transition-colors"
        >
          {isGenerating ? <LoaderCircle className="h-3 w-3 animate-spin" /> : <Check className="h-3 w-3" />}
          生成规划
        </button>
      </div>
    </div>
  )
}

/** 冷启动选择卡片 */
function ColdStartChoice({ onQuick, onSocratic }: { onQuick: () => void; onSocratic: () => void }) {
  return (
    <div className="grid grid-cols-1 gap-3 mt-2">
      <button
        onClick={onQuick}
        className="flex items-start gap-3 p-4 rounded-lg border border-border bg-card hover:border-primary/50 hover:bg-primary/5 transition-all text-left"
      >
        <div className="p-2 rounded-lg bg-yellow-500/10 text-yellow-600">
          <Zap className="h-5 w-5" />
        </div>
        <div>
          <p className="text-sm font-medium mb-1">⚡ 快速启动</p>
          <p className="text-xs text-muted-foreground">一句话告诉我你的目标，我直接生成方案</p>
        </div>
      </button>
      <button
        onClick={onSocratic}
        className="flex items-start gap-3 p-4 rounded-lg border border-border bg-card hover:border-primary/50 hover:bg-primary/5 transition-all text-left"
      >
        <div className="p-2 rounded-lg bg-primary/10 text-primary">
          <MessageSquare className="h-5 w-5" />
        </div>
        <div>
          <p className="text-sm font-medium mb-1">💬 一步步聊聊</p>
          <p className="text-xs text-muted-foreground">我提问你回答，我们一起完善规划</p>
        </div>
      </button>
    </div>
  )
}

export default function ChatPage() {
  const [messages, setMessages] = useState<ChatMessage[]>([])
  const [input, setInput] = useState("")
  const [sending, setSending] = useState(false)
  const [loadingHistory, setLoadingHistory] = useState(true)
  const [hasProfile, setHasProfile] = useState<boolean | null>(null)
  const [showQuickInput, setShowQuickInput] = useState(false)
  const [showSocraticReply, setShowSocraticReply] = useState(false)
  const [isGenerating, setIsGenerating] = useState(false)
  const [lastUpdated, setLastUpdated] = useState<string | null>(null)
  const messagesEndRef = useRef<HTMLDivElement>(null)
  let nextId = useRef(1)

  useEffect(() => {
    loadHistory()
  }, [])

  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: "smooth" })
  }, [messages])

  const loadHistory = async () => {
    try {
      // 先检查是否有用户画像 → 判断冷启动
      const profileRes = await memoryApi.getProfile()
      const profileExists = profileRes.code === 200 && profileRes.data !== null
      setHasProfile(profileExists)
      setShowQuickInput(false)
      setShowSocraticReply(false)
      if (profileExists && profileRes.data?.lastUpdated) {
        setLastUpdated(profileRes.data.lastUpdated)
      }

      const res = await memoryApi.getRecentConversations(5)
      const historyMessages: ChatMessage[] = []
      if (res.data?.conversations) {
        for (const conv of res.data.conversations) {
          for (const msg of conv.messages) {
            historyMessages.push({
              id: nextId.current++,
              role: msg.role as "user" | "assistant",
              content: msg.content,
            })
          }
        }
      }

      if (historyMessages.length > 0) {
        setMessages(historyMessages)
      } else if (!profileExists) {
        // 无历史且无画像 → 发送冷启动消息
        setMessages([{
          id: nextId.current++,
          role: "assistant",
          content: "你好！我是你的 private agent 👋\n\n看起来你还没有设定目标。你想怎么开始？",
        }])
      } else {
        setMessages([{
          id: nextId.current++,
          role: "assistant",
          content: "你好！我是你的 private agent 👋\n今天有什么我可以帮助你的吗？",
        }])
      }
    } catch {
      setMessages([{
        id: nextId.current++,
        role: "assistant",
        content: "你好！我是你的 private agent 👋\n今天有什么我可以帮助你的吗？",
      }])
      setHasProfile(false)
    } finally {
      setLoadingHistory(false)
    }
  }

  const handleSend = async (text?: string) => {
    const msg = (text || input).trim()
    if (!msg || sending) return

    const userMsg: ChatMessage = {
      id: nextId.current++,
      role: "user",
      content: msg,
    }

    setMessages(prev => [...prev, userMsg])
    setInput("")
    setSending(true)

    try {
      const res = await agentApi.chat(msg)
      if (res.data) {
        setMessages(prev => [...prev, {
          id: nextId.current++,
          role: "assistant",
          content: res.data!.reply,
        }])
        if (res.data.has_profile) {
          setHasProfile(true)
        }
      } else {
        // 显示后端返回的具体错误信息
        setMessages(prev => [...prev, {
          id: nextId.current++,
          role: "assistant",
          content: res.message || "抱歉，我暂时无法回复，请稍后再试。",
        }])
      }
    } catch {
      setMessages(prev => [...prev, {
        id: nextId.current++,
        role: "assistant",
        content: "网络连接失败，请检查网络后重试。",
      }])
    } finally {
      setSending(false)
    }
  }

  // 快速启动：用户已输入一句话 → 调用生成规划
  const handleQuickSubmit = async (text: string) => {
    setIsGenerating(true)
    const weekMatch = text.match(/(\d+)\s*周/)
    const hourMatch = text.match(/(\d+)\s*小时/)
    try {
      const res = await agentApi.generatePlan({
        goal: text,
        duration_weeks: weekMatch ? parseInt(weekMatch[1]) : 12,
        daily_hours: hourMatch ? parseInt(hourMatch[1]) : 3,
      })
      if (res.code === 200) {
        setMessages(prev => [...prev, {
          id: nextId.current++,
          role: "assistant",
          content: "✅ 规划已生成！可以在「我的规划」页面查看详情。",
        }])
        setHasProfile(true)
      } else {
        setMessages(prev => [...prev, {
          id: nextId.current++,
          role: "assistant",
          content: "生成规划失败，请稍后再试。",
        }])
      }
    } catch {
      setMessages(prev => [...prev, {
        id: nextId.current++,
        role: "assistant",
        content: "网络错误，请稍后再试。",
      }])
    } finally {
      setIsGenerating(false)
      setShowQuickInput(false)
    }
  }

  // 点击"快速启动"按钮
  const handleQuickClick = () => {
    setShowQuickInput(true)
  }

  // 点击"一步步聊聊"按钮
  const handleSocraticClick = () => {
    setShowSocraticReply(true)
    setShowQuickInput(false)
    setMessages(prev => [...prev, {
      id: nextId.current++,
      role: "assistant",
      content: "好的！那我们一步步来。\n\n首先，你的核心目标是什么？\n\n例如：考研英语目标80分、3个月瘦20斤、学会Python数据分析",
    }])
  }

  return (
    <AppLayout>
      <div className="h-[calc(100vh-3rem)] flex flex-col">
        {/* Chat Header */}
        <div className="px-6 py-4 border-b border-border">
          <div className="flex items-center gap-2">
            <MessageSquare className="h-5 w-5" />
            <h1 className="font-semibold">private agent</h1>
            {hasProfile && lastUpdated && (
              <span className="text-[10px] px-2 py-0.5 rounded-full bg-primary/10 text-primary ml-2">
                续接上次对话 · {new Date(lastUpdated).toLocaleDateString()}
              </span>
            )}
          </div>
          <p className="text-sm text-muted-foreground mt-1">有记忆、会成长的 AI 学习伙伴</p>
        </div>

        {/* Messages Area */}
        <div className="flex-1 overflow-y-auto p-6">
          <div className="max-w-3xl mx-auto space-y-4">
            {loadingHistory ? (
              <div className="flex items-center justify-center py-20">
                <LoaderCircle className="h-6 w-6 animate-spin text-muted-foreground" />
              </div>
            ) : (
              messages.map((message) => (
                <div
                  key={message.id}
                  className={`flex gap-3 ${message.role === "user" ? "justify-end" : "justify-start"}`}
                >
                  {/* AI Avatar */}
                  {message.role === "assistant" && (
                    <div className="flex-shrink-0 w-8 h-8 rounded-full bg-primary/10 flex items-center justify-center mt-[5px]">
                      <Sparkles className="h-4 w-4 text-primary" />
                    </div>
                  )}

                  <div className="max-w-[80%]">
                    <div
                      className={`px-4 py-3 rounded-lg whitespace-pre-line ${
                        message.role === "user"
                          ? "bg-primary text-primary-foreground"
                          : "bg-muted"
                      }`}
                    >
                      <p className="text-sm">{message.content}</p>
                    </div>

                    {/* 冷启动：没有画像时一直显示选择卡片，让用户可返回重新选 */}
                    {message.role === "assistant" && !hasProfile && messages.filter(m => m.role === "assistant").length >= 1 && !showQuickInput && (
                      <>
                        {!showSocraticReply && (
                          <ColdStartChoice onQuick={handleQuickClick} onSocratic={handleSocraticClick} />
                        )}
                        {showSocraticReply && (
                          <div className="mt-1">
                            <button
                              onClick={() => setShowSocraticReply(false)}
                              className="flex items-center gap-1 text-xs text-muted-foreground hover:text-foreground transition-colors"
                            >
                              ← 返回重新选择启动方式
                            </button>
                          </div>
                        )}
                      </>
                    )}

                    {/* 快速启动输入框 */}
                    {message.role === "assistant" && showQuickInput && (
                      <QuickStartCard onSubmit={handleQuickSubmit} isGenerating={isGenerating} onBack={() => setShowQuickInput(false)} />
                    )}
                  </div>
                </div>
              ))
            )}
            <div ref={messagesEndRef} />
          </div>
        </div>

        {/* Input Area */}
        <div className="p-4 border-t border-border">
          <div className="max-w-3xl mx-auto">
            <div className="flex gap-2">
              <input
                type="text"
                value={input}
                onChange={(e) => setInput(e.target.value)}
                onKeyDown={(e) => e.key === "Enter" && handleSend()}
                placeholder={hasProfile ? "输入你的问题..." : "先通过上方卡片创建规划，或直接提问..."}
                disabled={sending}
                className="flex-1 px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring disabled:opacity-50"
              />
              <button
                onClick={() => handleSend()}
                disabled={sending}
                className="px-4 py-2.5 rounded-md bg-primary text-primary-foreground hover:bg-primary/90 transition-colors disabled:opacity-50"
              >
                {sending ? <LoaderCircle className="h-4 w-4 animate-spin" /> : <Send className="h-4 w-4" />}
              </button>
            </div>
          </div>
        </div>
      </div>
    </AppLayout>
  )
}
