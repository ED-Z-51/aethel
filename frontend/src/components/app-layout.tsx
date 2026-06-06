"use client"

import { TopBar } from "@/components/top-bar"
import { Sidebar } from "@/components/sidebar"
import { useState, useEffect } from "react"
import { useRouter } from "next/navigation"
import { useAuthStore } from "@/lib/store"
import { LoaderCircle } from "lucide-react"

export function AppLayout({ children }: { children: React.ReactNode }) {
  const router = useRouter()
  const { isLoggedIn } = useAuthStore()
  const [sidebarOpen, setSidebarOpen] = useState(true)
  const [checking, setChecking] = useState(true)

  useEffect(() => {
    // 检查登录状态，未登录则跳转
    const token = localStorage.getItem("aethel_token")
    if (!token) {
      router.replace("/auth/login")
    } else {
      setChecking(false)
    }
  }, [router])

  useEffect(() => {
    const handleToggle = (event: Event) => {
      const customEvent = event as CustomEvent<{ open: boolean }>
      setSidebarOpen(customEvent.detail.open)
    }

    window.addEventListener("sidebarToggle", handleToggle)
    return () => window.removeEventListener("sidebarToggle", handleToggle)
  }, [])

  if (checking) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-gray-50">
        <LoaderCircle className="h-8 w-8 animate-spin text-indigo-500" />
      </div>
    )
  }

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
  return classes.filter(Boolean).join(" ")
}