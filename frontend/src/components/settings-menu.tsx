"use client"

import { useState, useEffect, useRef } from "react"
import { Settings, User, LogOut, HelpCircle, Keyboard, MoreVertical } from "lucide-react"
import Link from "next/link"
import { cn } from "@/lib/utils"

interface SettingsMenuProps {
  isOpen: boolean
  onOpenChange: (open: boolean) => void
}

export function SettingsMenu({ isOpen, onOpenChange }: SettingsMenuProps) {
  const [showMenu, setShowMenu] = useState(false)
  const menuRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    setShowMenu(isOpen)
  }, [isOpen])

  const toggleMenu = () => {
    const newState = !showMenu
    setShowMenu(newState)
    onOpenChange(newState)
  }

  // 点击外部关闭菜单
  useEffect(() => {
    const handleClickOutside = (event: MouseEvent) => {
      if (menuRef.current && !menuRef.current.contains(event.target as Node)) {
        setShowMenu(false)
        onOpenChange(false)
      }
    }

    document.addEventListener("mousedown", handleClickOutside)
    return () => document.removeEventListener("mousedown", handleClickOutside)
  }, [onOpenChange])

  return (
    <div className="relative" ref={menuRef}>
      <button
        onClick={toggleMenu}
        className="p-1.5 rounded-md hover:bg-muted transition-colors"
        title="更多选项"
      >
        <MoreVertical className="h-4 w-4" />
      </button>

      {showMenu && (
        <div className="absolute right-0 top-10 w-48 bg-popover border border-border rounded-lg shadow-lg z-50">
          <div className="p-1">
            <Link
              href="/settings"
              className="flex items-center gap-2 px-3 py-2 rounded-md text-sm hover:bg-muted transition-colors text-foreground"
              onClick={() => {
                setShowMenu(false)
                onOpenChange(false)
              }}
            >
              <Settings className="h-4 w-4" />
              <span>设置</span>
            </Link>
            <Link
              href="/settings/account"
              className="flex items-center gap-2 px-3 py-2 rounded-md text-sm hover:bg-muted transition-colors text-foreground"
              onClick={() => {
                setShowMenu(false)
                onOpenChange(false)
              }}
            >
              <User className="h-4 w-4" />
              <span>账户设置</span>
            </Link>
            <div className="h-px bg-border my-1" />
            <Link
              href="/help"
              className="flex items-center gap-2 px-3 py-2 rounded-md text-sm hover:bg-muted transition-colors text-foreground"
              onClick={() => {
                setShowMenu(false)
                onOpenChange(false)
              }}
            >
              <HelpCircle className="h-4 w-4" />
              <span>帮助中心</span>
            </Link>
            <Link
              href="/shortcuts"
              className="flex items-center gap-2 px-3 py-2 rounded-md text-sm hover:bg-muted transition-colors text-foreground"
              onClick={() => {
                setShowMenu(false)
                onOpenChange(false)
              }}
            >
              <Keyboard className="h-4 w-4" />
              <span>快捷键</span>
            </Link>
            <div className="h-px bg-border my-1" />
            <button
              onClick={() => {
                setShowMenu(false)
                onOpenChange(false)
                // 这里可以添加退出登录逻辑
                console.log("退出登录")
              }}
              className="flex items-center gap-2 px-3 py-2 rounded-md text-sm hover:bg-muted transition-colors text-destructive w-full text-left"
            >
              <LogOut className="h-4 w-4" />
              <span>退出登录</span>
            </button>
          </div>
        </div>
      )}
    </div>
  )
}