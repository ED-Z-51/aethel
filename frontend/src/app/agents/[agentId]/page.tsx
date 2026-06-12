"use client"

import { AppLayout } from "@/components/app-layout"
import { ConversationList } from "@/components/conversation-list"
import { Send, Sparkles, LoaderCircle, Users } from "lucide-react"
import { useEffect, useState, useRef } from "react"
import { agentsApi, memoryApi } from "@/lib/api"
import { useParams } from "next/navigation"

type ChatMsg = { id: number; role: "user" | "assistant"; content: string }

/** 生成唯一的本地 conversationId（agent 专属） */
function makeConvId(agentId: string): string {
  return `agent_${agentId}_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`
}

export default function AgentChatPage() {
  const params = useParams()
  const agentId = params.agentId as string

  const [messages, setMessages] = useState<ChatMsg[]>([])
  const [input, setInput] = useState("")
  const [sending, setSending] = useState(false)
  const [loadingHistory, setLoadingHistory] = useState(true)
  const [convLoading, setConvLoading] = useState(true)
  const [conversationId, setConversationId] = useState<string | null>(null)
  const [agentInfo, setAgentInfo] = useState<{ name: string; role: string; description?: string } | null>(null)
  const messagesEndRef = useRef<HTMLDivElement>(null)
  const nextId = useRef(1)

  // 从 localStorage 恢复 conversationId 和 agentInfo
  useEffect(() => {
    if (!agentId) return
    const saved = localStorage.getItem(`agent_conv_state_${agentId}`)
    if (saved) {
      try {
        const parsed = JSON.parse(saved)
        setConversationId(parsed.conversationId || null)
        setAgentInfo(parsed.agentInfo || null)
      } catch { /* ignore */ }
    }
    // 若无 conversationId，创建一个
    if (!localStorage.getItem(`agent_conv_state_${agentId}`)) {
      const newId = makeConvId(agentId)
      setConversationId(newId)
      localStorage.setItem(`agent_conv_state_${agentId}`, JSON.stringify({ conversationId: newId }))
    }
    loadMessages(agentId)
  }, [agentId])

  // 加载该 agent 的对话消息
  const loadMessages = async (agentId: string) => {
    setLoadingHistory(true)
    nextId.current = 1
    try {
      const saved = localStorage.getItem(`agent_chat_${agentId}`)
      if (saved) {
        const parsed = JSON.parse(saved)
        setMessages(parsed.messages || [])
        if (parsed.agentInfo) setAgentInfo(parsed.agentInfo)
      }
    } catch { /* ignore */ }
    finally { setLoadingHistory(false) }
  }

  // 自动滚动
  useEffect(() => { messagesEndRef.current?.scrollIntoView({ behavior: "smooth" }) }, [messages])

  // 每次消息变化保存到 localStorage
  useEffect(() => {
    if (!agentId || messages.length === 0 || loadingHistory) return
    localStorage.setItem(`agent_chat_${agentId}`, JSON.stringify({ messages, agentInfo }))
  }, [messages, agentInfo, agentId, loadingHistory])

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
        // 更新 agent 信息
        const info: typeof agentInfo = { name: data.agent_name, role: data.agent_role, description: data.agent_description }
        setAgentInfo(info)
        localStorage.setItem(`agent_conv_state_${agentId}`, JSON.stringify({
          conversationId: data.conversation_id,
          agentInfo: info,
        }))
      } else {
        setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: res.message || "抱歉，我暂时无法回复。" }])
      }
    } catch {
      setMessages(prev => [...prev, { id: nextId.current++, role: "assistant", content: "网络连接失败，请检查网络后重试。" }])
    } finally { setSending(false) }
  }

  const handleNewConversation = () => {
    const newId = makeConvId(agentId)
    setConversationId(newId)
    setMessages([])
    localStorage.setItem(`agent_conv_state_${agentId}`, JSON.stringify({ conversationId: newId, agentInfo }))
    localStorage.removeItem(`agent_chat_${agentId}`)
  }

  return (
    <AppLayout>
      <div className="h-[calc(100vh-3rem)] relative">
        <div className="h-full flex flex-col">
          {/* ── 消息区域 ── */}
          <div className="flex-1 overflow-y-auto p-6">
            <div className="max-w-3xl mx-auto space-y-4">
              {loadingHistory ? (
                <div className="flex items-center justify-center py-20"><LoaderCircle className="h-6 w-6 animate-spin text-muted-foreground" /></div>
              ) : messages.length === 0 ? (
                <div className="flex flex-col items-center justify-center py-20 text-center text-muted-foreground">
                  <Users className="h-10 w-10 mb-3 opacity-30" />
                  <p className="text-sm font-medium mb-1">
                    开始与 {agentInfo?.name || "定制 Agent"} 对话
                  </p>
                  <p className="text-xs max-w-md">
                    {agentInfo?.description || (agentInfo?.role
                      ? `作为「${agentInfo.role}」，为你提供专业的建议和帮助`
                      : "发送第一条消息开始对话")}
                  </p>
                </div>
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
      </div>
    </AppLayout>
  )
}