"use client"

import { Sun, Moon } from "lucide-react"
import { useThemeStore } from "@/lib/store"
import { cn } from "@/lib/utils"

interface ThemeToggleProps {
  className?: string
}

export function ThemeToggle({ className }: ThemeToggleProps) {
  const { theme, toggleTheme } = useThemeStore()

  return (
    <button
      onClick={toggleTheme}
      className={cn(
        "flex items-center gap-2 px-3 py-1.5 rounded-md transition-colors",
        "border border-border",
        "hover:bg-muted",
        className
      )}
      title={theme === 'light' ? '切换到深色模式' : '切换到浅色模式'}
    >
      {theme === 'light' ? (
        <Moon className="h-4 w-4" />
      ) : (
        <Sun className="h-4 w-4" />
      )}
      <span className="text-sm">
        {theme === 'light' ? '深色' : '浅色'}
      </span>
    </button>
  )
}