"use client"

import { AppLayout } from "@/components/app-layout"
import { Send, MessageSquare, Sparkles, Loader2 } from "lucide-react"
import { useEffect, useState } from "react"
import { agentApi, memoryApi } from "@/lib/api"

type ChatMessage = { id: number; role: "user" | "assistant"; content: string }

export default function ChatPage() {
  const [messages, setMessages] = useState<ChatMessage[]>([
    { id: 1, role: "assistant", content: "你好！我是你的规划 Agent。今天有什么我可以帮助你的吗？" },
  ])
  const [input, setInput] = useState("")
  const [sending, setSending] = useState(false)
  const [loadingHistory, setLoadingHistory] = useState(true)

  useEffect(() => {
    loadHistory()
  }, [])

  const loadHistory = async () => {
    try {
      const res = await memoryApi.getRecentConversations(5)
      if (res.data?.conversations) {
        const historyMessages: ChatMessage[] = []
        let id = 2
        for (const conv of res.data.conversations) {
          for (const msg of conv.messages) {
            historyMessages.push({
              id: id++,
              role: msg.role as "user" | "assistant",
              content: msg.content,
            })
          }
        }
        if (historyMessages.length > 0) {
          setMessages(prev => [...prev, ...historyMessages])
        }
      }
    } catch {
      // 无历史记录时保持默认欢迎语
    } finally {
      setLoadingHistory(false)
    }
  }

  const handleSend = async () => {
    if (!input.trim() || sending) return

    const userMsg: ChatMessage = {
      id: messages.length + 1,
      role: "user",
      content: input,
    }

    setMessages(prev => [...prev, userMsg])
    setInput("")
    setSending(true)

    try {
      const res = await agentApi.chat(input)
      if (res.data) {
        setMessages(prev => [...prev, {
          id: prev.length + 1,
          role: "assistant",
          content: res.data!.reply,
        }])
      } else {
        const errorMsg = res.message?.includes("API Key")
          ? "AI 服务暂未配置 API Key，请在「设置」页面上配置。"
          : "抱歉，我暂时无法回复，请稍后再试。"
        setMessages(prev => [...prev, {
          id: prev.length + 1,
          role: "assistant",
          content: errorMsg,
        }])
      }
    } catch {
      setMessages(prev => [...prev, {
        id: prev.length + 1,
        role: "assistant",
        content: "网络连接失败，请检查后端是否已启动。",
      }])
    } finally {
      setSending(false)
    }
  }

  return (
    <AppLayout>
      <div className="h-[calc(100vh-3rem)] flex flex-col">
        {/* Chat Header */}
        <div className="px-6 py-4 border-b border-border">
          <div className="flex items-center gap-2">
            <MessageSquare className="h-5 w-5" />
            <h1 className="font-semibold">AI 对话</h1>
          </div>
          <p className="text-sm text-muted-foreground mt-1">与规划 Agent 进行智能对话</p>
        </div>

        {/* Messages Area */}
        <div className="flex-1 overflow-y-auto p-6">
          <div className="max-w-3xl mx-auto space-y-4">
            {messages.map((message) => (
              <div
                key={message.id}
                className={`flex gap-3 ${message.role === "user" ? "justify-end" : "justify-start"}`}
              >
                {/* AI Logo Avatar */}
                {message.role === "assistant" && (
                  <div className="flex-shrink-0 w-8 h-8 rounded-full bg-primary/10 flex items-center justify-center mt-[5px]">
                    <Sparkles className="h-4 w-4 text-primary" />
                  </div>
                )}

                <div
                  className={`max-w-[80%] px-4 py-3 rounded-lg ${
                    message.role === "user"
                      ? "bg-primary text-primary-foreground"
                      : "bg-muted"
                  }`}
                >
                  <p className="text-sm">{message.content}</p>
                </div>
              </div>
            ))}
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
                placeholder="输入你的问题..."
                disabled={sending}
                className="flex-1 px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring disabled:opacity-50"
              />
              <button
                onClick={handleSend}
                disabled={sending}
                className="px-4 py-2.5 rounded-md bg-primary text-primary-foreground hover:bg-primary/90 transition-colors disabled:opacity-50"
              >
                {sending ? <Loader2 className="h-4 w-4 animate-spin" /> : <Send className="h-4 w-4" />}
              </button>
            </div>
          </div>
        </div>
      </div>
    </AppLayout>
  )
}