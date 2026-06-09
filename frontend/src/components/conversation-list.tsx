"use client"

import { Plus, Search, LoaderCircle, PanelRightOpen } from "lucide-react"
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
    <div className="absolute right-6 top-0 h-full flex flex-col items-end justify-start pt-[calc(10vh-50px)] z-50 pointer-events-none">
      {/* 收起状态：右侧浮动胶囊 */}
      {!panelOpen && (
        <div className="flex items-center gap-0.5 px-2 py-1.5 rounded-full border border-border bg-card shadow-sm pointer-events-auto">
          <button onClick={onNew} className="p-1.5 rounded-full text-muted-foreground hover:text-foreground hover:bg-muted transition-colors" title="新建对话">
            <Plus className="h-4 w-4" />
          </button>
          <button className="p-1.5 rounded-full text-muted-foreground hover:text-foreground hover:bg-muted transition-colors" title="搜索对话">
            <Search className="h-4 w-4" />
          </button>
          <button onClick={togglePanel} className="p-1.5 rounded-full text-muted-foreground hover:text-foreground hover:bg-muted transition-colors" title="展开对话列表">
            <PanelRightOpen className="h-4 w-4" />
          </button>
        </div>
      )}

      {/* 展开状态：浮动面板 — absolute 浮在对话页上方，不挤占布局 */}
      {panelOpen && (
        <div className="absolute right-0 top-0 pt-[calc(10vh-50px)] pr-4 pointer-events-auto">
          <div className="rounded-xl border border-border bg-card shadow-md flex flex-col overflow-hidden"
            style={{ height: "80vh", width: "17rem" }}>
            {/* 头部 */}
            <div className="flex items-center justify-between px-4 py-3 border-b border-border flex-shrink-0">
              <span className="text-sm font-medium">对话历史</span>
              <button onClick={togglePanel} className="p-1 rounded-md text-muted-foreground hover:text-foreground hover:bg-muted transition-colors" title="收起列表">
                <PanelRightOpen className="h-4 w-4" />
              </button>
            </div>

            {/* 搜索框 */}
            <div className="px-4 py-2 flex-shrink-0">
              <div className="flex items-center gap-2 px-3 py-1.5 rounded-md bg-muted/50 text-muted-foreground text-xs">
                <Search className="h-3.5 w-3.5" />
                <span>搜索对话</span>
              </div>
            </div>

            {/* 列表 */}
            <div className="flex-1 overflow-y-auto px-2 py-1 space-y-0.5">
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
                      <PanelRightOpen className="h-3.5 w-3.5 mt-0.5 flex-shrink-0" />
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
      )}
    </div>
  )
}
