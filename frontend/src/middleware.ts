/**
 * Aethel 路由守卫 — Edge 层中间件
 *
 * 在请求到达页面之前执行，检查认证状态：
 * - 未登录 → 重定向到 /auth/login
 * - 已登录且访问 auth 页 → 重定向到 /
 *
 * 注意：middleware 运行在 Edge 环境，无法访问 localStorage，
 *       因此通过读取 aethel_token cookie 判断登录状态。
 *       该 cookie 在 api.ts 的 setToken/clearToken 中同步维护。
 */

import { NextResponse } from "next/server"
import type { NextRequest } from "next/server"

/** 公开路径白名单（无需认证） */
const PUBLIC_PATHS = ["/auth/login", "/auth/register"]

/** 静态资源前缀 */
const STATIC_PREFIXES = ["/_next", "/static", "/favicon.ico"]

export function middleware(request: NextRequest) {
  const { pathname } = request.nextUrl

  // ── 放行静态资源 ──
  if (STATIC_PREFIXES.some((prefix) => pathname.startsWith(prefix))) {
    return NextResponse.next()
  }

  // ── 放行 API 代理（后端自己校验 JWT） ──
  if (pathname.startsWith("/api")) {
    return NextResponse.next()
  }

  // ── 检查认证 cookie ──
  const token = request.cookies.get("aethel_token")?.value
  const isLoggedIn = !!token && token.length > 0

  // ── 已登录用户访问登录/注册页 → 跳首页 ──
  if (isLoggedIn && PUBLIC_PATHS.includes(pathname)) {
    return NextResponse.redirect(new URL("/", request.url))
  }

  // ── 未登录用户访问受保护页面 → 跳登录 ──
  if (!isLoggedIn && !PUBLIC_PATHS.includes(pathname)) {
    const loginUrl = new URL("/auth/login", request.url)
    // 保留目标页面，登录后可以跳回
    loginUrl.searchParams.set("redirect", pathname)
    return NextResponse.redirect(loginUrl)
  }

  return NextResponse.next()
}

export const config = {
  matcher: [
    /*
     * 匹配所有路径，排除：
     * - _next/static（Next.js 静态资源）
     * - _next/image（图片优化 API）
     * - favicon.ico
     */
    "/((?!_next/static|_next/image|favicon.ico).*)",
  ],
}