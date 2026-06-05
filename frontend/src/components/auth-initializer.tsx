"use client"

import { useEffect } from "react"
import { useAuthStore } from "@/lib/store"

/**
 * 应用初始化时恢复用户登录会话
 * 放在 RootLayout 中，确保全局只执行一次
 */
export function AuthInitializer() {
  const restoreSession = useAuthStore((s) => s.restoreSession)

  useEffect(() => {
    restoreSession()
  }, [restoreSession])

  return null
}
