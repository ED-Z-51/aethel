"use client"

import { AppLayout } from "@/components/app-layout"
import { ConversationList } from "@/components/conversation-list"
import { Send, Sparkles, LoaderCircle, Plus, Search, PanelRightOpen } from "lucide-react"
import { useEffect, useState, useRef, useCallback } from "react"
import { agentsApi } from "@/lib/api"
import { useParams } from "next/navigation"
import { useConversationStore, type ConversationItem } from "@/lib/store"
import { cn } from "@/lib/utils"

type ChatMsg = { id: number; role: "user" | "assistant"; content: string }

/** 生成唯一的 conversationId */
function makeConvId(agentId: string): string {
  return `agent_${agentId}_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`
}

/** 保存一条 agent 对话记录到 localStorage 列表 */
function saveConvToList(agentId: string, convId: string, title: string) {
  const key = `agent_conv_list_${agentId}`
  const raw = localStorage.getItem(key)
  const list: { id: string; title: string; date: string }[] = raw ? JSON.parse(raw) : []
  // 去重
  if (!list.some(c => c.id === convId)) {
    list.unshift({ id: convId, title, date: new Date().toISOString() })
    localStorage.setItem(key, JSON.stringify(list.slice(0, 30)))
  }
}

/** 加载 agent 对话列表 */
function loadConvList(agentId: string): ConversationItem[] {
  const raw = localStorage.getItem(`agent_conv_list_${agentId}`)
  if (!raw) return []
  try { return JSON.parse(raw) } catch { return [] }
}

function formatDate(dateStr: string): string {
  const d = new Date(dateStr)
  const now = new Date()
  const diff = now.getTime() - d.getTime()
  const days = Math.floor(diff / 86400000)
  if (days === 0) return "今天"
  if (days === 1) return "昨天"
  if (days < 7) return `${days}天前`
  return `${d.getMonth() + 1}/${d.getDate()}`
}

export default function AgentChatPage() {
  const params = useParams()
  const agentId = params.agentId as string

  const [messages, setMessages] = useState<ChatMsg[]>([])
  const [input, setInput] = useState("")
  const [sending, setSending] = useState(false)
  const [loadingHistory, setLoadingHistory] = useState(true)
  const [greeting, setGreeting] = useState(false)
  const [conversationId, setConversationId] = useState<string | null>(null)
  const [agentInfo, setAgentInfo] = useState<{ name: string; role: string; description?: string } | null>(null)
  const [panelOpen, setPanelOpen] = useState(false)
  const [convList, setConvList] = useState<ConversationItem[]>([])
  const messagesEndRef = useRef<HTMLDivElement>(null)
  const nextId = useRef(1)
  const greetingFetched = useRef(false)

  // 初始化：恢复或创建 conversationId，加载历史，获取问候
  useEffect(() => {
    if (!agentId) return
    setConvList(loadConvList(agentId))
    const saved = localStorage.getItem(`agent_conv_state_${agentId}`)
    let convId: string
    if (saved) {
      try {
        const parsed = JSON.parse(saved)
        convId = parsed.conversationId || makeConvId(agentId)
        if (parsed.agentInfo) setAgentInfo(parsed.agentInfo)
      } catch { convId = makeConvId(agentId) }
    } else {
      convId = makeConvId(agentId)
    }
    setConversationId(convId)
    localStorage.setItem(`agent_conv_state_${agentId}`, JSON.stringify({ conversationId: convId, agentInfo }))
    loadMessages(agentId, convId)
  }, [agentId])

  // 加载历史消息，如果没有则自动获取问候语
  const loadMessages = async (id: string, convId: string) => {
    setLoadingHistory(true)
    nextId.current = 1
    try {
      // 使用 conversationId 加载，确保切换会话能正确加载历史
      const saved = localStorage.getItem(`agent_chat_${convId}`)
      if (saved) {
        const parsed = JSON.parse(saved)
        if (parsed.messages?.length > 0) {
          setMessages(parsed.messages)
          if (parsed.agentInfo) setAgentInfo(parsed.agentInfo)
          setLoadingHistory(false)
          return
        }
      }
      await fetchGreeting(id, convId)
    } catch { /* ignore */ }
    finally { setLoadingHistory(false) }
  }

  // 获取 Agent 问候语
  const fetchGreeting = async (id: string, convId: string) => {
    if (greetingFetched.current) return
    greetingFetched.current = true
    setGreeting(true)
    try {
      const res = await agentsApi.getGreeting(id)
      if (res.code === 200 && res.data?.reply) {
        const greetingMsg: ChatMsg = { id: nextId.current++, role: "assistant", content: res.data.reply }
        setMessages([greetingMsg])
        // 使用 conversationId 保存问候语消息
        localStorage.setItem(`agent_chat_${convId}`, JSON.stringify({ messages: [greetingMsg], agentInfo }))
        saveConvToList(id, convId, res.data.reply.slice(0, 20))
        setConvList(loadConvList(id))
      }
    } catch { /* ignore */ }
    finally { setGreeting(false) }
  }

  // 自动滚动
  useEffect(() => { messagesEndRef.current?.scrollIntoView({ behavior: "smooth" }) }, [messages])

  // 保存消息到 localStorage（使用 conversationId 作为 key，确保切换会话能正确加载）
  useEffect(() => {
    if (!agentId || !conversationId || messages.length === 0 || loadingHistory || greeting) return
    localStorage.setItem(`agent_chat_${conversationId}`, JSON.stringify({ messages, agentInfo }))
  }, [messages, agentInfo, agentId, conversationId, loadingHistory, greeting])

  const handleSend = async (text?: string) => {
    const msg = (text || input).trim()
    if (!msg || sending) return

    setMessages(prev => [...prev, { id: nextId.current++, role: "user", content: msg }])
    setInput("")
    setSending(true)

    try {
      const res = await agentsApi.chat(agentId, msg, conversationId || undefined)
      if (res.code === 200 && res.data) {
        const data = res.data
        setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: data.reply }])
        setConversationId(data.conversation_id)
        const info = { name: data.agent_name, role: data.agent_role, description: data.agent_description }
        setAgentInfo(info)
        localStorage.setItem(`agent_conv_state_${agentId}`, JSON.stringify({ conversationId: data.conversation_id, agentInfo: info }))
      } else {
        setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: res.message || "抱歉，我暂时无法回复。" }])
      }
    } catch {
      setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "网络连接失败，请检查网络后重试。" }])
    } finally { setSending(false) }
  }

  const handleNewConversation = () => {
    greetingFetched.current = false
    const newId = makeConvId(agentId)
    setConversationId(newId)
    setMessages([])
    localStorage.setItem(`agent_conv_state_${agentId}`, JSON.stringify({ conversationId: newId, agentInfo }))
    localStorage.removeItem(`agent_chat_${agentId}`)
    fetchGreeting(agentId, newId)
  }

  const handleSelectConversation = (convId: string) => {
    if (convId === conversationId) return
    setConversationId(convId)
    setPanelOpen(false)
    setMessages([])
    greetingFetched.current = true
    setLoadingHistory(true)
    try {
      const saved = localStorage.getItem(`agent_chat_${convId}`)
      if (saved) {
        const parsed = JSON.parse(saved)
        if (parsed.messages?.length > 0) {
          setMessages(parsed.messages)
          if (parsed.agentInfo) setAgentInfo(parsed.agentInfo)
        }
      }
    } catch { /* ignore */ }
    finally { setLoadingHistory(false) }
  }

  return (
    <AppLayout>
      <div className="h-[calc(100vh-3rem)] relative">
        <div className="h-full flex flex-col">
          {/* ── 消息区域 ── */}
          <div className="flex-1 overflow-y-auto p-6">
            <div className="max-w-3xl mx-auto space-y-4">
              {loadingHistory || greeting ? (
                <div className="flex items-center justify-center py-20"><LoaderCircle className="h-6 w-6 animate-spin text-muted-foreground" /></div>
              ) : (
                messages.map((message) => (
                  <div key={message.id} className={`flex gap-3 ${message.role === "user" ? "justify-end" : "justify-start"}`}>
                    {message.role === "assistant" && (
                      <div className="flex-shrink-0 w-8 h-8 rounded-full bg-primary/10 flex items-center justify-center mt-[5px]">
                        <Sparkles className="h-4 w-4 text-primary" />
                      </div>
                    )}
                    <div className="max-w-[80%]">
                      <div className={`px-4 py-3 rounded-lg whitespace-pre-line ${
                        message.role === "user"
                          ? "bg-primary text-primary-foreground"
                          : "bg-muted"
                      }`}>
                        <p className="text-sm">{message.content}</p>
                      </div>
                    </div>
                  </div>
                ))
              )}
              {sending && (
                <div className="flex gap-3">
                  <div className="flex-shrink-0 w-8 h-8 rounded-full bg-primary/10 flex items-center justify-center mt-[5px]">
                    <Sparkles className="h-4 w-4 text-primary" />
                  </div>
                  <div className="max-w-[80%] rounded-lg px-4 py-3 bg-muted">
                    <LoaderCircle className="h-4 w-4 animate-spin text-muted-foreground" />
                  </div>
                </div>
              )}
              <div ref={messagesEndRef} />
            </div>
          </div>

          {/* ── 底部输入 ── */}
          <div className="p-4 border-t border-border flex-shrink-0">
            <div className="max-w-3xl mx-auto">
              <div className="flex gap-2">
                <input
                  type="text"
                  value={input}
                  onChange={(e) => setInput(e.target.value)}
                  onKeyDown={(e) => e.key === "Enter" && handleSend()}
                  placeholder={`对 ${agentInfo?.name || "Agent"} 说点什么...`}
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

        {/* ── 右侧浮动对话列表（匹配 private agent 样式） ── */}
        <div className="absolute right-6 top-0 h-full flex flex-col items-end justify-start pt-[calc(10vh-50px)] z-50 pointer-events-none">
          {!panelOpen && (
            <div className="flex items-center gap-0.5 px-2 py-1.5 rounded-full border border-border bg-card shadow-sm pointer-events-auto">
              <button onClick={handleNewConversation} className="p-1.5 rounded-full text-muted-foreground hover:text-foreground hover:bg-muted transition-colors" title="新建对话">
                <Plus className="h-4 w-4" />
              </button>
              <button className="p-1.5 rounded-full text-muted-foreground hover:text-foreground hover:bg-muted transition-colors" title="搜索对话">
                <Search className="h-4 w-4" />
              </button>
              <button onClick={() => setPanelOpen(true)} className="p-1.5 rounded-full text-muted-foreground hover:text-foreground hover:bg-muted transition-colors" title="展开对话列表">
                <PanelRightOpen className="h-4 w-4" />
              </button>
            </div>
          )}
          {panelOpen && (
            <div className="absolute right-0 top-0 pt-[calc(10vh-50px)] pr-4 pointer-events-auto">
              <div className="rounded-xl border border-border bg-card shadow-md flex flex-col overflow-hidden" style={{ height: "80vh", width: "17rem" }}>
                <div className="flex items-center justify-between px-4 py-3 border-b border-border flex-shrink-0">
                  <span className="text-sm font-medium">对话历史</span>
                  <button onClick={() => setPanelOpen(false)} className="p-1 rounded-md text-muted-foreground hover:text-foreground hover:bg-muted transition-colors">
                    <PanelRightOpen className="h-4 w-4" />
                  </button>
                </div>
                <div className="px-4 py-2 flex-shrink-0">
                  <div className="flex items-center gap-2 px-3 py-1.5 rounded-md bg-muted/50 text-muted-foreground text-xs">
                    <Search className="h-3.5 w-3.5" />
                    <span>搜索对话</span>
                  </div>
                </div>
                <div className="flex-1 overflow-y-auto px-2 py-1 space-y-0.5">
                  {convList.length === 0 ? (
                    <p className="text-xs text-muted-foreground text-center py-8">暂无对话记录</p>
                  ) : (
                    convList.map((conv) => (
                      <button key={conv.id} onClick={() => handleSelectConversation(conv.id)}
                        className={cn("w-full text-left px-3 py-2 rounded-md text-sm transition-colors",
                          conversationId === conv.id ? "bg-primary/10 text-primary" : "text-muted-foreground hover:bg-muted hover:text-foreground"
                        )}>
                        <div className="flex items-start gap-2">
                          <PanelRightOpen className="h-3.5 w-3.5 mt-0.5 flex-shrink-0" />
                          <div className="min-w-0 flex-1">
                            <p className="truncate text-xs">{conv.title || "新对话"}</p>
                            <p className="text-[10px] text-muted-foreground/60 mt-0.5">{formatDate(conv.date)}</p>
                          </div>
                        </div>
                      </button>
                    ))
                  )}
                </div>
              </div>
            </div>
          )}
        </div>
      </div>
    </AppLayout>
  )
}