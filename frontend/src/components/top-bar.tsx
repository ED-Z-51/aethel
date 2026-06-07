"use client"

import { Sparkles, Menu } from "lucide-react"
import Link from "next/link"
import { cn } from "@/lib/utils"
import { SettingsMenu } from "./settings-menu"
import { useState } from "react"

export function TopBar() {
  const [sidebarOpen, setSidebarOpen] = useState(true)
  const [settingsOpen, setSettingsOpen] = useState(false)

  const toggleSidebar = () => {
    setSidebarOpen(!sidebarOpen)
    // 通知侧边栏组件状态变化
    window.dispatchEvent(new CustomEvent('sidebarToggle', { detail: { open: !sidebarOpen } }))
  }

  return (
    <header className="fixed top-0 left-0 right-0 h-12 bg-background border-b border-border flex items-center justify-between px-4 z-50">
      {/* Logo & Sidebar Toggle */}
      <div className="flex items-center gap-2">
        <button
          onClick={toggleSidebar}
          className="p-1.5 rounded-md hover:bg-muted transition-colors"
          title={sidebarOpen ? "隐藏侧边栏" : "显示侧边栏"}
        >
          <Menu className="h-4 w-4" />
        </button>
        <Link href="/" className="flex items-center gap-2">
          <Sparkles className="h-4 w-4" />
          <span className="font-semibold text-sm">Aethel</span>
          <span className="text-[11px] text-muted-foreground/60 hidden sm:inline">有记忆、会成长的 AI 学习伙伴</span>
        </Link>
      </div>

      {/* Right Actions */}
      <div className="flex items-center gap-2">
        <SettingsMenu isOpen={settingsOpen} onOpenChange={setSettingsOpen} />
      </div>
    </header>
  )
}