"use client"

import { MessageSquare, Plus, PanelRightClose, PanelRightOpen, LoaderCircle } from "lucide-react"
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
    <>
      {/* 切换按钮 */}
      <button
        onClick={togglePanel}
        className="absolute right-0 top-4 z-10 p-1.5 rounded-l-md border border-border border-r-0 bg-card text-muted-foreground hover:text-foreground transition-colors"
        title={panelOpen ? "隐藏对话列表" : "显示对话列表"}
      >
        {panelOpen ? <PanelRightClose className="h-4 w-4" /> : <PanelRightOpen className="h-4 w-4" />}
      </button>

      {/* 右侧面板 */}
      <div
        className={cn(
          "h-full border-l border-border bg-card flex flex-col transition-all duration-300 ease-in-out overflow-hidden",
          panelOpen ? "w-60" : "w-0 border-l-0"
        )}
      >
        {/* 头部：新对话按钮 */}
        <div className="flex items-center justify-between px-3 py-3 border-b border-border flex-shrink-0">
          <span className="text-xs font-medium text-muted-foreground">对话列表</span>
          <button
            onClick={onNew}
            className="flex items-center gap-1 px-2 py-1 rounded-md text-xs bg-primary/10 text-primary hover:bg-primary/20 transition-colors"
          >
            <Plus className="h-3 w-3" />
            新对话
          </button>
        </div>

        {/* 列表 */}
        <div className="flex-1 overflow-y-auto px-2 py-2 space-y-1">
          {loading ? (
            <div className="flex items-center justify-center py-8">
              <LoaderCircle className="h-4 w-4 animate-spin text-muted-foreground" />
            </div>
          ) : conversations.length === 0 ? (
            <p className="text-xs text-muted-foreground text-center py-8">暂无对话记录</p>
          ) : (
            conversations.map((conv) => (
              <button
                key={conv.id}
                onClick={() => onSelect(conv.id)}
                className={cn(
                  "w-full text-left px-3 py-2 rounded-md text-sm transition-colors",
                  currentId === conv.id
                    ? "bg-primary/10 text-primary"
                    : "text-muted-foreground hover:bg-muted hover:text-foreground"
                )}
              >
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
    </>
  )
}