"use client"

import { Home, MessageSquare, Kanban, Clock, CheckSquare, Calendar, Users, User, Settings, X, Key, Check, Loader2 } from "lucide-react"
import Link from "next/link"
import { usePathname } from "next/navigation"
import { cn } from "@/lib/utils"
import { useState, useEffect } from "react"
import { ThemeToggle } from "@/components/theme-toggle"
import { useThemeStore } from "@/lib/store"
import { settingsApi } from "@/lib/api"

interface NavItem {
  label: string
  icon: any
  href: string
}

const navItems: NavItem[] = [
  { label: "首页", icon: Home, href: "/" },
  { label: "私人助理", icon: MessageSquare, href: "/chat" },
  { label: "我的规划", icon: Kanban, href: "/planning" },
  { label: "个人中心", icon: User, href: "/profile" },
  { label: "番茄钟", icon: Clock, href: "/timer" },
  { label: "待办清单", icon: CheckSquare, href: "/todos" },
  { label: "日历", icon: Calendar, href: "/calendar" },
  { label: "定制Agent", icon: Users, href: "/agents" },
]

export function Sidebar() {
  const pathname = usePathname()
  const [isOpen, setIsOpen] = useState(true)
  const [showSettings, setShowSettings] = useState(false)
  const { theme } = useThemeStore()
  const [apiKey, setApiKey] = useState("")
  const [hasCustomKey, setHasCustomKey] = useState(false)
  const [saving, setSaving] = useState(false)
  const [message, setMessage] = useState<{ type: "success" | "error"; text: string } | null>(null)

  useEffect(() => {
    const handleToggle = (event: Event) => {
      const customEvent = event as CustomEvent<{ open: boolean }>
      setIsOpen(customEvent.detail.open)
    }

    window.addEventListener('sidebarToggle', handleToggle)
    return () => window.removeEventListener('sidebarToggle', handleToggle)
  }, [])

  useEffect(() => {
    if (showSettings) loadApiKey()
  }, [showSettings])

  const loadApiKey = async () => {
    try {
      const res = await settingsApi.getApiKey()
      if (res.code === 200 && res.data) {
        setHasCustomKey(res.data.hasCustomKey)
      }
    } catch { /* ignore */ }
  }

  const handleSaveKey = async () => {
    if (!apiKey.trim()) return
    setSaving(true)
    setMessage(null)
    try {
      const res = await settingsApi.saveApiKey(apiKey.trim())
      if (res.code === 200) {
        setHasCustomKey(true)
        setMessage({ type: "success", text: "API Key 已保存" })
        setApiKey("")
      } else {
        setMessage({ type: "error", text: res.message || "保存失败" })
      }
    } catch {
      setMessage({ type: "error", text: "保存失败" })
    } finally { setSaving(false) }
  }

  return (
    <>
      <aside
        className={cn(
          "fixed left-0 top-12 bottom-0 bg-secondary/50 border-r border-border flex flex-col transition-all duration-300 ease-in-out z-40",
          isOpen ? "w-60" : "w-0 overflow-hidden"
        )}
      >
        <nav className="flex-1 px-2 pt-3">
          {navItems.map((item) => {
            const Icon = item.icon
            const isActive = pathname === item.href

            return (
              <Link
                key={item.href}
                href={item.href}
                className={cn(
                  "flex items-center gap-3 px-3 py-2 rounded-md text-sm transition-colors",
                  "hover:bg-muted",
                  isActive ? "bg-muted text-foreground" : "text-muted-foreground"
                )}
              >
                <Icon className="h-4 w-4 flex-shrink-0" />
                <span className="whitespace-nowrap">{item.label}</span>
              </Link>
            )
          })}
        </nav>

        {/* 底部：齿轮图标打开设置面板 */}
        <div className="p-3 border-t border-border">
          <button
            onClick={() => setShowSettings(true)}
            className="flex items-center gap-3 px-3 py-2 rounded-md text-sm text-muted-foreground hover:bg-muted transition-colors w-full"
          >
            <Settings className="h-4 w-4 flex-shrink-0" />
            <span className="whitespace-nowrap">设置</span>
          </button>
        </div>
      </aside>

      {/* 设置面板（覆盖层） */}
      {showSettings && (
        <div className="fixed inset-0 z-50 flex items-start justify-center pt-20 bg-black/20" onClick={() => setShowSettings(false)}>
          <div className="w-96 p-6 rounded-xl border border-border bg-card shadow-lg" onClick={e => e.stopPropagation()}>
            <div className="flex items-center justify-between mb-4">
              <h2 className="font-semibold">设置</h2>
              <button onClick={() => setShowSettings(false)} className="p-1 rounded-md hover:bg-muted transition-colors">
                <X className="h-4 w-4" />
              </button>
            </div>

            {/* 主题切换 */}
            <div className="mb-4 p-3 rounded-lg border border-border">
              <div className="flex items-center justify-between">
                <div>
                  <p className="text-sm font-medium">主题模式</p>
                  <p className="text-xs text-muted-foreground">{theme === "light" ? "浅色模式" : "深色模式"}</p>
                </div>
                <ThemeToggle />
              </div>
            </div>

            {/* API Key */}
            <div className="mb-4 p-3 rounded-lg border border-border">
              <div className="flex items-center gap-2 mb-2">
                <Key className="h-4 w-4 text-muted-foreground" />
                <span className="text-sm font-medium">API 密钥</span>
                {hasCustomKey && <Check className="h-3 w-3 text-green-500" />}
              </div>
              <input
                type="password"
                value={apiKey}
                onChange={(e) => setApiKey(e.target.value)}
                placeholder={hasCustomKey ? "输入新 Key 更新" : "sk-..."}
                className="w-full px-3 py-1.5 rounded-md border border-border bg-background text-sm outline-none focus:ring-1 focus:ring-primary mb-2"
              />
              <div className="flex gap-2">
                <button onClick={handleSaveKey} disabled={saving || !apiKey.trim()}
                  className="px-3 py-1 rounded-md bg-primary text-primary-foreground text-xs hover:bg-primary/90 disabled:opacity-50">
                  {saving ? "保存中..." : "保存"}
                </button>
                {hasCustomKey && (
                  <button onClick={async () => { await settingsApi.deleteApiKey(); setHasCustomKey(false) }}
                    className="px-3 py-1 rounded-md border border-border text-xs text-muted-foreground hover:bg-muted">
                    恢复默认
                  </button>
                )}
              </div>
              {message && <p className={`text-xs mt-1 ${message.type === "success" ? "text-green-600" : "text-red-600"}`}>{message.text}</p>}
            </div>

            <p className="text-xs text-muted-foreground">未设置时使用服务端默认 DeepSeek 配置</p>
          </div>
        </div>
      )}
    </>
  )
}