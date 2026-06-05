/**
 * Aethel 鍓嶇 API 璋冪敤灞?
 *
 * 缁熶竴澶勭悊锛?
 * - Base URL锛堥€氳繃 Next.js rewrites 浠ｇ悊鍒板悗绔級
 * - JWT Token 鑷姩鎼哄甫
 * - 鍝嶅簲瑙ｆ瀽
 * - 401 鑷姩璺宠浆鐧诲綍
 */

// ========== 鍩虹閰嶇疆 ==========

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

// ========== 閫氱敤璇锋眰鏂规硶 ==========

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
    // 閲嶅畾鍚戝埌鐧诲綍椤碉紙濡傛灉涓嶅湪鐧诲綍椤碉級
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

// ========== 璁よ瘉 API ==========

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

// ========== 鐣寗閽?API ==========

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
  /** 寮€濮嬬暘鑼勯挓 */
  start(params: {
    task_name?: string
    task_id?: string
    duration_minutes?: number
    tag?: string
    source?: string
  }) {
    return post<ActiveTimer>("/timer/start", params)
  },

  /** 鏆傚仠 */
  pause(timerId: string) {
    return post<ActiveTimer>("/timer/pause", { timer_id: timerId })
  },

  /** 鎭㈠ */
  resume(timerId: string) {
    return post<ActiveTimer>("/timer/resume", { timer_id: timerId })
  },

  /** 瀹屾垚 */
  complete(timerId: string) {
    return post<{ timer_id: string; status: string; actual_duration_seconds: number }>(
      "/timer/complete",
      { timer_id: timerId }
    )
  },

  /** 褰撳墠鐘舵€侊紙鍓嶇姣忕杞锛?*/
  getCurrent() {
    return get<ActiveTimer | null>("/timer/current")
  },

  /** 浠婃棩璁板綍 */
  getToday() {
    return get<TodayData>("/timer/today")
  },
}

// ========== 缁熻 API ==========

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

// ========== 瀛楁鍛藉悕杞崲 ==========

function snakeToCamel(obj: any): any {
  if (obj === null || obj === undefined) return obj
  if (Array.isArray(obj)) return obj.map(snakeToCamel)
  if (typeof obj !== "object" || obj instanceof Date) return obj
  const result: Record<string, any> = {}
  for (const [key, value] of Object.entries(obj)) {
    const camelKey = key.replace(/_([a-z])/g, (_, c) => c.toUpperCase())
    result[camelKey] = snakeToCamel(value)
  }
  return result
}

// ========== 瑙勫垝 Agent API ==========

import type {
  ApiChatResponse, ApiAdjustment, ApiDashboardMetrics,
  ApiDailyReport, ApiCalendarData, ApiConversation,
  ApiGeneratePlanResponse, ApiPlan,
} from "./types"

export const agentApi = {
  chat(message: string) {
    return post<ApiChatResponse>("/agent/chat", { message })
  },
  generatePlan(params: { goal: string; duration_weeks: number; daily_hours: number; current_level?: string }) {
    return post<ApiGeneratePlanResponse>("/agent/generate-plan", params)
  },
}

// ========== 瑙勫垝绠＄悊 API ==========

export const planningApi = {
  async getCurrent() {
    const res = await get<ApiPlan>("/plans/current")
    if (res.data) res.data = snakeToCamel(res.data)
    return res as any
  },
  adjust(planId: string, reason: string) {
    return post<ApiAdjustment>("/plans/adjust", { plan_id: planId, reason })
  },
  acceptAdjustment(adjustmentId: string) {
    return post<{ plan_id: string; updated_at: string; version: string; change_log: { time: string; changes: string[] }[] }>(
      "/plans/adjust/accept", { adjustment_id: adjustmentId }
    )
  },
  feedbackIntention(params: { adjustment_id: string; intention_tag: string; confirmed: boolean; correction?: string }) {
    return post<{ adjustment_id: string; intention_tag: string; confirmed: boolean; recorded: boolean }>(
      "/plans/adjust/intention", params
    )
  },
  rejectAdjustment(adjustmentId: string) {
    return post<void>("/plans/adjust/reject", { adjustment_id: adjustmentId })
  },
}

// ========== 浠〃鐩?API ==========

export const dashboardApi = {
  async getMetrics() {
    const res = await get<ApiDashboardMetrics>("/dashboard/metrics")
    if (res.data) res.data = snakeToCamel(res.data)
    return res as any
  },
}

// ========== 鎶ュ憡 API ==========

export const reportsApi = {
  getDaily(date?: string) {
    return get<ApiDailyReport>(`/reports/daily${date ? "?date=" + date : ""}`)
  },
  getAdjustmentPatterns(days: number = 7) {
    return get<{ total_adjustments: number; patterns: any[]; ai_summary: string }>(
      `/reports/adjustment-patterns?days=${days}`
    )
  },
}

// ========== 鏃ュ巻 API ==========

export const calendarApi = {
  getPhases() {
    return get<ApiCalendarData>("/calendar/phases")
  },
}

// ========== 瀹氬埗 Agent API ==========

import type { ApiAgent } from "./types"

export const agentsApi = {
  list() {
    return get<{ agents: ApiAgent[] }>("/agents")
  },
  create(data: { name: string; role: string; linked_to_main_goal: boolean }) {
    return post<ApiAgent>("/agents", data)
  },
  setLinkStatus(agentId: string, linked: boolean) {
    return patch<ApiAgent>(`/agents/${agentId}/link`, { linked_to_main_goal: linked })
  },
}

// ========== 璁板繂绯荤粺 API ==========

export const memoryApi = {
  getRecentConversations(limit: number = 10) {
    return get<{ conversations: ApiConversation[]; total: number }>(`/memory/recent?limit=${limit}`)
  },
}
