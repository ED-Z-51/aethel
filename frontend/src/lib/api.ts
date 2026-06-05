/**
 * Aethel 前端 API 调用层
 *
 * 统一处理：
 * - Base URL（通过 Next.js rewrites 代理到后端）
 * - JWT Token 自动携带
 * - 响应解析
 * - 401 自动跳转登录
 */

// ========== 基础配置 ==========

const BASE_URL = "/api"

function getToken(): string | null {
  if (typeof window !== "undefined") {
    return localStorage.getItem("aethel_token")
  }
  return null
}

export function setToken(token: string) {
  localStorage.setItem("aethel_token", token)
}

export function clearToken() {
  localStorage.removeItem("aethel_token")
  localStorage.removeItem("aethel_user")
}

export function isAuthenticated(): boolean {
  return !!getToken()
}

// ========== 通用请求方法 ==========

interface ApiResponse<T> {
  code: number
  message: string
  data: T | null
}

async function request<T>(
  method: string,
  path: string,
  body?: Record<string, unknown>
): Promise<ApiResponse<T>> {
  const headers: Record<string, string> = {
    "Content-Type": "application/json",
  }

  const token = getToken()
  if (token) {
    headers["Authorization"] = `Bearer ${token}`
  }

  const res = await fetch(`${BASE_URL}${path}`, {
    method,
    headers,
    body: body ? JSON.stringify(body) : undefined,
  })

  if (res.status === 401) {
    clearToken()
    // 重定向到登录页（如果不在登录页）
    if (typeof window !== "undefined" && !window.location.pathname.startsWith("/auth")) {
      window.location.href = "/auth/login"
    }
  }

  const json: ApiResponse<T> = await res.json()
  return json
}

async function get<T>(path: string): Promise<ApiResponse<T>> {
  return request<T>("GET", path)
}

async function post<T>(path: string, body?: Record<string, unknown>): Promise<ApiResponse<T>> {
  return request<T>("POST", path, body)
}

async function patch<T>(path: string, body?: Record<string, unknown>): Promise<ApiResponse<T>> {
  return request<T>("PATCH", path, body)
}

async function del<T>(path: string): Promise<ApiResponse<T>> {
  return request<T>("DELETE", path)
}

// ========== 认证 API ==========

export interface LoginData {
  token: string
  user: { user_id: string; username: string }
}

export interface RegisterData {
  user_id: string
  username: string
}

export const authApi = {
  login(username: string, password: string) {
    return post<LoginData>("/auth/login", { username, password })
  },

  register(username: string, password: string, email?: string) {
    return post<RegisterData>("/auth/register", { username, password, email })
  },
}

// ========== 番茄钟 API ==========

export interface ActiveTimer {
  timer_id: string
  task_name: string | null
  task_id: string | null
  tag: string | null
  duration_minutes: number
  status: "running" | "paused" | "completed"
  start_time: string
  end_time: string
  elapsed_seconds: number
  remaining_seconds: number
}

export interface SessionRecord {
  record_id: string
  task_name: string | null
  task_id: string | null
  tag: string | null
  duration_seconds: number
  status: "completed" | "interrupted"
  completed_at: string
}

export interface TodaySummary {
  completed_count: number
  total_minutes: number
  streak_count: number
}

export interface TodayData {
  sessions: SessionRecord[]
  summary: TodaySummary
}

export const timerApi = {
  /** 开始番茄钟 */
  start(params: {
    task_name?: string
    task_id?: string
    duration_minutes?: number
    tag?: string
    source?: string
  }) {
    return post<ActiveTimer>("/timer/start", params)
  },

  /** 暂停 */
  pause(timerId: string) {
    return post<ActiveTimer>("/timer/pause", { timer_id: timerId })
  },

  /** 恢复 */
  resume(timerId: string) {
    return post<ActiveTimer>("/timer/resume", { timer_id: timerId })
  },

  /** 完成 */
  complete(timerId: string) {
    return post<{ timer_id: string; status: string; actual_duration_seconds: number }>(
      "/timer/complete",
      { timer_id: timerId }
    )
  },

  /** 当前状态（前端每秒轮询） */
  getCurrent() {
    return get<ActiveTimer | null>("/timer/current")
  },

  /** 今日记录 */
  getToday() {
    return get<TodayData>("/timer/today")
  },
}

// ========== 统计 API ==========

export interface StatsData {
  period: string
  total_pomodoros: number
  total_minutes: number
  daily_pomodoros: number[]
  daily_completion_rates: number[]
  tags_distribution: Record<string, number>
  completion_rate: number
  average_duration: number
  longest_streak: number
}

export const statsApi = {
  getSummary(period: string = "week") {
    return get<StatsData>(`/stats/summary?period=${period}`)
  },
}

// ========== Todo API ==========

export interface TodoItem {
  todo_id: string
  title: string
  priority: "P0" | "P1" | "P2"
  stage: string | null
  source: "planning" | "manual"
  status: "pending" | "completed"
  due_date: string | null
  created_at: string
  completed_at: string | null
}

export interface TodoListData {
  todos: TodoItem[]
  summary: {
    total: number
    completed: number
    from_planning: number
    from_manual: number
  }
}

export const todoApi = {
  list(params?: { status?: string; source?: string; date?: string }) {
    const query = new URLSearchParams()
    if (params?.status) query.set("status", params.status)
    if (params?.source) query.set("source", params.source)
    if (params?.date) query.set("date", params.date)
    const qs = query.toString()
    return get<TodoListData>(`/todos${qs ? "?" + qs : ""}`)
  },

  create(data: {
    title: string
    priority?: string
    stage?: string
    source?: string
    plan_task_id?: string
    due_date?: string
  }) {
    return post<TodoItem>("/todos", data)
  },

  complete(todoId: string) {
    return patch<TodoItem>(`/todos/${todoId}/complete`)
  },

  delete(todoId: string) {
    return del<void>(`/todos/${todoId}`)
  },

  dailySummary(startDate?: string, endDate?: string) {
    const query = new URLSearchParams()
    if (startDate) query.set("start_date", startDate)
    if (endDate) query.set("end_date", endDate)
    const qs = query.toString()
    return get<{ daily: { date: string; total: number; completed: number }[] }>(
      `/todos/daily-summary${qs ? "?" + qs : ""}`
    )
  },
}