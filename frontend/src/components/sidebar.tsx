"use client"

import { Home, MessageSquare, Kanban, Clock, CheckSquare, Calendar, Users, User, Settings } from "lucide-react"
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
  { label: "private agent", icon: MessageSquare, href: "/chat" },
  { label: "定制Agent", icon: Users, href: "/agents" },
  { label: "番茄钟", icon: Clock, href: "/timer" },
  { label: "待办清单", icon: CheckSquare, href: "/todos" },
  { label: "日历", icon: Calendar, href: "/calendar" },
  { label: "我的规划", icon: Kanban, href: "/planning" },
  { label: "个人中心", icon: User, href: "/profile" },
]

export function Sidebar() {
  const pathname = usePathname()
  const [isOpen, setIsOpen] = useState(true)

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

      {/* 底部齿轮 → 设置页面 */}
      <div className="p-3 border-t border-border">
        <Link
          href="/settings"
          className={cn(
            "flex items-center gap-3 px-3 py-2 rounded-md text-sm transition-colors",
            pathname === "/settings" ? "bg-muted text-foreground" : "text-muted-foreground hover:bg-muted"
          )}
        >
          <Settings className="h-4 w-4 flex-shrink-0" />
          <span className="whitespace-nowrap">设置</span>
        </Link>
      </div>
    </aside>
  )
}