"use client"

import { MessageSquare, Plus, PanelRightClose, PanelRightOpen, Search, LoaderCircle } from "lucide-react"
import { cn } from "@/lib/utils"
import { useConversationStore, type ConversationItem } from "@/lib/store"

interface ConversationListProps {
  loading?: boolean
  onSelect: (id: string) => void
  onNew: () => void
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

function getTitle(conv: ConversationItem): string {
  return conv.title || "新对话"
}

export function ConversationList({ loading, onSelect, onNew }: ConversationListProps) {
  const { conversations, currentId, panelOpen, togglePanel } = useConversationStore()

  return (
    <div className="relative h-full flex items-start pt-[10vh]">
      {/* 浮动切换按钮组（三个图标） */}
      <div className="absolute -left-10 top-[10vh] z-20 flex flex-col items-center gap-1.5 p-1.5 rounded-lg border border-border bg-card shadow-sm">
        <button onClick={togglePanel} className="p-1.5 rounded-md text-muted-foreground hover:text-foreground hover:bg-muted transition-colors" title={panelOpen ? "隐藏" : "显示"}>
          {panelOpen ? <PanelRightClose className="h-4 w-4" /> : <PanelRightOpen className="h-4 w-4" />}
        </button>
        <button onClick={onNew} className="p-1.5 rounded-md text-muted-foreground hover:text-foreground hover:bg-muted transition-colors" title="新建对话">
          <Plus className="h-4 w-4" />
        </button>
        <button className="p-1.5 rounded-md text-muted-foreground hover:text-foreground hover:bg-muted transition-colors" title="搜索">
          <Search className="h-4 w-4" />
        </button>
      </div>

      {/* 右侧浮动画板 */}
      <div
        className={cn(
          "rounded-xl border border-border bg-card shadow-md flex flex-col transition-all duration-300 ease-in-out overflow-hidden",
          panelOpen ? "w-56" : "w-0 border-0"
        )}
        style={{ height: "70vh" }}
      >
        <div className="flex items-center justify-between px-3 py-3 border-b border-border flex-shrink-0">
          <span className="text-xs font-medium text-muted-foreground">对话历史</span>
        </div>

        <div className="flex-1 overflow-y-auto px-2 py-2 space-y-1">
          {loading ? (
            <div className="flex items-center justify-center py-8"><LoaderCircle className="h-4 w-4 animate-spin text-muted-foreground" /></div>
          ) : conversations.length === 0 ? (
            <p className="text-xs text-muted-foreground text-center py-8">暂无对话记录</p>
          ) : (
            conversations.map((conv) => (
              <button key={conv.id} onClick={() => onSelect(conv.id)}
                className={cn("w-full text-left px-3 py-2 rounded-md text-sm transition-colors",
                  currentId === conv.id ? "bg-primary/10 text-primary" : "text-muted-foreground hover:bg-muted hover:text-foreground"
                )}>
                <div className="flex items-start gap-2">
                  <MessageSquare className="h-3.5 w-3.5 mt-0.5 flex-shrink-0" />
                  <div className="min-w-0 flex-1">
                    <p className="truncate text-xs">{getTitle(conv)}</p>
                    <p className="text-[10px] text-muted-foreground/60 mt-0.5">{formatDate(conv.date)}</p>
                  </div>
                </div>
              </button>
            ))
          )}
        </div>
      </div>
    </div>
  )
}
