"use client"

import { Home, MessageSquare, Kanban, Clock, CheckSquare, Calendar, Users, User, Settings, ChevronDown, Plus } from "lucide-react"
import Link from "next/link"
import { usePathname } from "next/navigation"
import { cn } from "@/lib/utils"
import { useState, useEffect } from "react"
import { agentsApi } from "@/lib/api"

interface NavItem {
  label: string
  icon: any
  href: string
}

interface AgentItem {
  agent_id: string
  name: string
  role: string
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
  const [agentsExpanded, setAgentsExpanded] = useState(false)
  const [agents, setAgents] = useState<AgentItem[]>([])

  // 加载定制 Agent 列表
  useEffect(() => {
    const loadAgents = async () => {
      try {
        const res = await agentsApi.list()
        if (res.code === 200 && res.data) {
          setAgents(res.data.agents || [])
        }
      } catch { /* ignore */ }
    }
    loadAgents()
  }, [])

  // 当路径以 /agents/ 开头时自动展开
  useEffect(() => {
    if (pathname.startsWith("/agents/") && pathname !== "/agents") {
      setAgentsExpanded(true)
    }
  }, [pathname])

  useEffect(() => {
    const handleToggle = (event: Event) => {
      const customEvent = event as CustomEvent<{ open: boolean }>
      setIsOpen(customEvent.detail.open)
    }

    window.addEventListener('sidebarToggle', handleToggle)
    return () => window.removeEventListener('sidebarToggle', handleToggle)
  }, [])

  const isAgentActive = (agentId: string) => pathname === `/agents/${agentId}`

  return (
    <aside
      className={cn(
        "fixed left-0 top-12 bottom-0 bg-secondary/50 border-r border-border flex flex-col transition-all duration-300 ease-in-out z-40",
        isOpen ? "w-60" : "w-0 overflow-hidden"
      )}
    >
      <nav className="flex-1 px-2 pt-3 overflow-y-auto">
        {navItems.map((item) => {
          const Icon = item.icon
          const isActive = pathname === item.href

          // 定制Agent → 特殊处理：可展开
          if (item.label === "定制Agent") {
            return (
              <div key={item.href}>
                <div className="flex items-center">
                  <Link
                    href={item.href}
                    className={cn(
                      "flex items-center gap-3 px-3 py-2 rounded-md text-sm transition-colors flex-1",
                      "hover:bg-muted",
                      isActive ? "bg-muted text-foreground" : "text-muted-foreground"
                    )}
                  >
                    <Icon className="h-4 w-4 flex-shrink-0" />
                    <span className="whitespace-nowrap">{item.label}</span>
                  </Link>
                  {/* 展开/收起按钮：鼠标经过时显示 */}
                  <button
                    onClick={(e) => { e.preventDefault(); setAgentsExpanded(!agentsExpanded) }}
                    className={cn(
                      "p-1.5 mr-1 rounded-md text-muted-foreground hover:bg-muted hover:text-foreground transition-all",
                      agents.length > 0 ? "opacity-100" : "opacity-0 group-hover:opacity-100"
                    )}
                    title={agentsExpanded ? "收起" : "展开"}
                  >
                    <ChevronDown className={cn("h-3.5 w-3.5 transition-transform", agentsExpanded && "rotate-180")} />
                  </button>
                </div>
                {/* 子列表：已创建的 Agent 列表 */}
                {agentsExpanded && agents.length > 0 && (
                  <div className="ml-6 space-y-0.5 mt-0.5 mb-1">
                    {agents.map((agent) => {
                      const active = isAgentActive(agent.agent_id)
                      return (
                        <Link
                          key={agent.agent_id}
                          href={`/agents/${agent.agent_id}`}
                          className={cn(
                            "flex items-center gap-2 px-3 py-1.5 rounded-md text-xs transition-colors",
                            "hover:bg-muted",
                            active ? "bg-muted text-foreground font-medium" : "text-muted-foreground"
                          )}
                        >
                          <span className="w-1.5 h-1.5 rounded-full bg-primary/50 flex-shrink-0" />
                          <span className="truncate">{agent.name}</span>
                          <span className="text-[9px] text-muted-foreground/50 ml-auto hidden group-hover:inline">
                            {agent.role?.substring(0, 2) || ""}
                          </span>
                        </Link>
                      )
                    })}
                  </div>
                )}
                {agentsExpanded && agents.length === 0 && (
                  <div className="ml-8 py-1 text-[10px] text-muted-foreground/50 italic">
                    暂无 Agent
                  </div>
                )}
              </div>
            )
          }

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