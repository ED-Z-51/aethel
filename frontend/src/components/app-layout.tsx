"use client"

import { TopBar } from "@/components/top-bar"
import { Sidebar } from "@/components/sidebar"
import { useState, useEffect } from "react"

export function AppLayout({ children }: { children: React.ReactNode }) {
  const [sidebarOpen, setSidebarOpen] = useState(true)

  useEffect(() => {
    const handleToggle = (event: Event) => {
      const customEvent = event as CustomEvent<{ open: boolean }>
      setSidebarOpen(customEvent.detail.open)
    }

    window.addEventListener('sidebarToggle', handleToggle)
    return () => window.removeEventListener('sidebarToggle', handleToggle)
  }, [])

  return (
    <div className="min-h-screen bg-background">
      <TopBar />
      <Sidebar />
      <main className={cn(
        "pt-12 min-h-screen transition-all duration-300 ease-in-out",
        sidebarOpen ? "ml-60" : "ml-0"
      )}>
        {children}
      </main>
    </div>
  )
}

function cn(...classes: (string | boolean | undefined)[]) {
  return classes.filter(Boolean).join(' ')
}