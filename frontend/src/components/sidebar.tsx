"use client"

import { Home, MessageSquare, Kanban, Clock, CheckSquare, Calendar, Users, BarChart3, Settings, Sparkles } from "lucide-react"
import Link from "next/link"
import { usePathname } from "next/navigation"
import { cn } from "@/lib/utils"
import { useState, useEffect } from "react"

interface NavItem {
  label: string
  icon: any
  href: string
}

const navItems: NavItem[] = [
  { label: "首页", icon: Home, href: "/" },
  { label: "AI对话", icon: MessageSquare, href: "/chat" },
  { label: "智能规划", icon: Kanban, href: "/planning" },
  { label: "番茄钟", icon: Clock, href: "/timer" },
  { label: "待办清单", icon: CheckSquare, href: "/todos" },
  { label: "日历", icon: Calendar, href: "/calendar" },
  { label: "定制Agent", icon: Users, href: "/agents" },
  { label: "数据报告", icon: BarChart3, href: "/reports" },
  { label: "设置", icon: Settings, href: "/settings" },
]

export function Sidebar() {
  const pathname = usePathname()
  const [isOpen, setIsOpen] = useState(true)

  // 监听侧边栏切换事件
  useEffect(() => {
    const handleToggle = (event: Event) => {
      const customEvent = event as CustomEvent<{ open: boolean }>
      setIsOpen(customEvent.detail.open)
    }

    window.addEventListener('sidebarToggle', handleToggle)
    return () => window.removeEventListener('sidebarToggle', handleToggle)
  }, [])

  return (
    <aside
      className={cn(
        "fixed left-0 top-12 bottom-0 bg-secondary/50 border-r border-border flex flex-col transition-all duration-300 ease-in-out z-40",
        isOpen ? "w-60" : "w-0 overflow-hidden"
      )}
    >
      <div className="p-3">
        <div className="flex items-center gap-2 px-2 py-1.5 text-xs text-muted-foreground">
          <Sparkles className="h-3 w-3" />
          <span>Aethel 主菜单</span>
        </div>
      </div>

      <nav className="flex-1 px-2">
        {navItems.map((item, index) => {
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

      <div className="p-3 border-t border-border">
        <div className="px-3 py-2 text-xs text-muted-foreground">
          <p>规划 Agent 在线</p>
          <p className="mt-1">3 个定制 Agent 活跃</p>
        </div>
      </div>
    </aside>
  )
}