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
  // 同步设置 cookie（供 middleware Edge 层路由守卫使用）
  document.cookie = `aethel_token=${token}; path=/; max-age=604800; SameSite=Lax`
}

export function clearToken() {
  localStorage.removeItem("aethel_token")
  localStorage.removeItem("aethel_user")
  localStorage.removeItem("aethel_current_conv")
  // 清除 cookie
  document.cookie = "aethel_token=; path=/; max-age=0"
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
  body?: Record<string, unknown>,
  timeoutMs?: number
): Promise<ApiResponse<T>> {
  const headers: Record<string, string> = {
    "Content-Type": "application/json",
  }

  const token = getToken()
  if (token) {
    headers["Authorization"] = `Bearer ${token}`
  }

  // 超时控制：用 AbortController + setTimeout，收到响应后清除超时
  // 避免 AbortSignal.timeout() 在 res.json() 阶段误杀（后端已保存但前端显示失败）
  const controller = new AbortController()
  let timeoutId: ReturnType<typeof setTimeout> | null = null
  if (timeoutMs) {
    timeoutId = setTimeout(() => controller.abort(), timeoutMs)
  }

  const fetchOptions: RequestInit = {
    method,
    headers,
    body: body ? JSON.stringify(body) : undefined,
    signal: controller.signal,
  }

  try {
    const res = await fetch(`${BASE_URL}${path}`, fetchOptions)
    // 收到响应后清除超时，res.json() 不受超时影响
    if (timeoutId) clearTimeout(timeoutId)

    if (res.status === 401) {
      clearToken()
      if (typeof window !== "undefined" && !window.location.pathname.startsWith("/login")) {
        window.location.href = "/login"
      }
    }

    const json: ApiResponse<T> = await res.json()
    return json
  } catch (err) {
    if (timeoutId) clearTimeout(timeoutId)
    throw err
  }
}

async function get<T>(path: string): Promise<ApiResponse<T>> {
  return request<T>("GET", path)
}

async function post<T>(path: string, body?: Record<string, unknown>, timeoutMs?: number): Promise<ApiResponse<T>> {
  return request<T>("POST", path, body, timeoutMs)
}

async function put<T>(path: string, body?: Record<string, unknown>): Promise<ApiResponse<T>> {
  return request<T>("PUT", path, body)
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
  plan_task_id?: string
  title: string
  priority: "P0" | "P1" | "P2"
  stage: string | null
  source: "planning" | "manual" | "daily_recurring"
  status: "pending" | "completed"
  due_date: string | null
  created_at?: string
  completed_at?: string | null
}

export interface TodoListData {
  todos: TodoItem[]
  summary: {
    total: number
    completed: number
    from_planning: number
    from_manual: number
    from_daily_recurring?: number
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

  /** Fix 4: 更新待办（标题/截止日期） */
  update(todoId: string, data: { title?: string; due_date?: string }) {
    return put<TodoItem>(`/todos/${todoId}`, data)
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

// ========== 字段命名转换 ==========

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

// ========== 规划 Agent API ==========

import type {
  ApiChatResponse, ApiAdjustment, ApiDashboardMetrics,
  ApiDailyReport, ApiCalendarData, ApiConversation,
  ApiGeneratePlanResponse, ApiPlan, ApiUserProfile,
} from "./types"

export const agentApi = {
  chat(message: string, conversationId?: string) {
    return post<ApiChatResponse>("/agent/chat", { message, conversation_id: conversationId }, 200000)
  },
  /** v2.1: 生成规划（带 phases 时直接保存，不调 LLM 重新生成） */
  generatePlan(params: { goal: string; duration_weeks: number; daily_hours: number; current_level?: string; phases?: any[] }) {
    return post<ApiGeneratePlanResponse>("/agent/generate-plan", params)
  },
  /** v2.1: 生成规划草稿（不保存，仅预览） */
  generatePlanDraft(params: { goal: string; duration_weeks: number; daily_hours: number; current_level?: string }) {
    return post<ApiGeneratePlanResponse>("/agent/plan-draft", params)
  },
  /** v2.2: 检查规划草案分类（不保存），补齐缺失维度供用户确认 */
  checkDraft(params: { phases: any[] }) {
    return post<{ complete: boolean; message: string; phases: any[]; phase_checks: any[] }>("/agent/check-draft", params)
  },
  /** 从对话中提取规划草案（供「确认AI规划」按钮使用） */
  extractPlan(conversationId: string) {
    return post<{ goal: string; duration_weeks: number; daily_hours: number; phases: any[] }>(
      "/agent/extract-plan",
      { conversation_id: conversationId },
      200000
    )
  },
  /** 总结日报：AI 聚合今日数据生成日报+调整询问 */
  dailyReview() {
    return post<{ reply: string; json_data: any; has_report: boolean; fallback?: boolean }>(
      "/agent/daily-review",
      {},
      200000
    )
  },
  /** 处理用户对日报调整询问的回复（完整决策树） */
  processDailyReview(data: { user_response: string }) {
    return post<{ reply: string; action: string; reasoning: string; plan_draft?: any; has_report_suggestions: boolean }>(
      "/agent/daily-review/process",
      data,
      200000
    )
  },
  /** 日报完成确认：执行 ⑧⑨⑩ */
  finalizeDailyReview(data: { reply: string; json_data: any; adjustment_summary?: string }) {
    return post<{ saved: boolean; report_date: string; message: string }>(
      "/agent/daily-review/finalize",
      data
    )
  },
}

// ========== 规划管理 API ==========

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
  // v2.0: 手动编辑 CRUD（注意：后端 Jackson 使用 SNAKE_CASE，字段名必须用下划线）
  createPhase(data: { planId: string; name: string; description?: string; weekStart: number; weekEnd: number; startDate?: string; endDate?: string }) {
    return post<{ phase_id: string; name: string }>("/plans/phases", {
      plan_id: data.planId,
      name: data.name,
      description: data.description,
      week_start: data.weekStart,
      week_end: data.weekEnd,
      start_date: data.startDate,
      end_date: data.endDate,
    })
  },
  updatePhase(data: { phaseId: string; name?: string; description?: string; weekStart?: number; weekEnd?: number; startDate?: string; endDate?: string; status?: string }) {
    return put<{ phase_id: string; updated: boolean }>("/plans/phases", {
      phase_id: data.phaseId,
      name: data.name,
      description: data.description,
      week_start: data.weekStart,
      week_end: data.weekEnd,
      start_date: data.startDate,
      end_date: data.endDate,
      status: data.status,
    })
  },
  deletePhase(phaseId: string) {
    return del<{ deleted: boolean }>(`/plans/phases/${phaseId}`)
  },
  createTask(data: { phaseId: string; planId: string; title: string; type?: string; priority?: string; estimatedMinutes?: number; taskCategory?: string }) {
    return post<{ task_id: string; title: string }>("/plans/tasks", {
      phase_id: data.phaseId,
      plan_id: data.planId,
      title: data.title,
      type: data.type || data.taskCategory || "daily",
      priority: data.priority,
      estimated_minutes: data.estimatedMinutes,
      task_category: data.taskCategory,
    })
  },
  updateTask(data: { taskId: string; title?: string; completed?: boolean; priority?: string; estimatedMinutes?: number }) {
    return put<{ task_id: string; updated: boolean }>("/plans/tasks", {
      task_id: data.taskId,
      title: data.title,
      completed: data.completed,
      priority: data.priority,
      estimated_minutes: data.estimatedMinutes,
    })
  },
  deleteTask(taskId: string) {
    return del<{ deleted: boolean }>(`/plans/tasks/${taskId}`)
  },
}

// ========== 仪表盘 API ==========

export const dashboardApi = {
  async getMetrics() {
    const res = await get<ApiDashboardMetrics>("/dashboard/metrics")
    if (res.data) res.data = snakeToCamel(res.data)
    return res as any
  },
}

// ========== 报告 API ==========

export const reportsApi = {
  getDaily(date?: string) {
    return get<ApiDailyReport>(`/reports/daily${date ? "?date=" + date : ""}`)
  },
  getAdjustmentPatterns(days: number = 7) {
    return get<{ total_adjustments: number; patterns: any[]; ai_summary: string }>(
      `/reports/adjustment-patterns?days=${days}`
    )
  },
  /** 获取日报历史列表 */
  getDailyHistory(limit: number = 30) {
    return get<{ report_id: string; report_date: string; ai_insight: string; adjustment_summary: string; status: string; created_at: string }[]>(
      `/reports/daily-history?limit=${limit}`
    )
  },
}

// ========== 日历 API ==========

export const calendarApi = {
  getPhases() {
    return get<ApiCalendarData>("/calendar/phases")
  },
  /** v2.2: 勾选/取消 daily_recurring 任务的完成状态 */
  toggleCompletion(planTaskId: string, completed: boolean, completionDate?: string) {
    return post<{ plan_task_id: string; completion_date: string; completed: boolean }>(
      "/calendar/completions",
      { plan_task_id: planTaskId, completed, completion_date: completionDate }
    )
  },
  /** 忽略每日任务（单日或后续所有） */
  ignoreDailyTask(planTaskId: string, date: string, scope: "today" | "future") {
    return post<{ scope: string; affected_dates: number }>(
      "/calendar/ignore-daily-task",
      { plan_task_id: planTaskId, date, scope }
    )
  },
}

// ========== 定制 Agent API ==========

import type { ApiAgent } from "./types"

export const agentsApi = {
  list() {
    return get<{ agents: ApiAgent[] }>("/agents")
  },
  create(data: { name: string; role: string; description?: string; linked_to_main_goal: boolean }) {
    return post<ApiAgent>("/agents", data)
  },
  setLinkStatus(agentId: string, linked: boolean) {
    return patch<ApiAgent>(`/agents/${agentId}/link`, { linked_to_main_goal: linked })
  },
  update(agentId: string, data: { name?: string; description?: string; linked_to_main_goal?: boolean }) {
    return put<ApiAgent>(`/agents/${agentId}`, data)
  },
  delete(agentId: string) {
    return del<void>(`/agents/${agentId}`)
  },
  /** 生成能力报告：基于 Agent 与用户的真实对话记录，由 Agent 自身评估 */
  generateReport(agentId: string, reportType?: string) {
    return post<{ report_id: string; status: string }>(`/agents/reports/generate/${agentId}${reportType ? `?reportType=${reportType}` : ""}`)
  },
  syncReport(reportId: string) {
    return post<{ synced: boolean; weakness_tags_updated: boolean }>(`/agents/reports/sync/${reportId}`)
  },
  deleteReport(reportId: string) {
    return del<void>(`/agents/reports/${reportId}`)
  },
  getAllReports(limit?: number) {
    return get<{ report_id: string; report_type: string; agent_name: string; agent_role: string; weakness_tags: string; tactical_suggestion: string; status: string; created_at: string; period_start: string; period_end: string }[]>(`/agents/reports/all${limit ? `?limit=${limit}` : ""}`)
  },
  getPendingReports() {
    return get<{ report_id: string; agent_id: string; report_type: string; tactical_suggestion: string; status: string; created_at: string }[]>("/agents/reports/pending")
  },
  getRecentReports(limit?: number) {
    return get<{ report_id: string; agent_id: string; report_type: string; tactical_suggestion: string; status: string; created_at: string }[]>(`/agents/reports/recent${limit ? `?limit=${limit}` : ""}`)
  },
  /** 与定制 Agent 对话 */
  getGreeting(agentId: string) {
    return get<{ reply: string }>(`/agents/${agentId}/greeting`)
  },
  chat(agentId: string, message: string, conversationId?: string) {
    return post<{ reply: string; conversation_id: string; agent_name: string; agent_role: string; agent_description?: string }>(
      `/agents/${agentId}/chat`,
      { message, conversation_id: conversationId },
      120000
    )
  },
}

// ========== API Key 设置 API ==========

export interface ApiKeyStatus {
  hasCustomKey: boolean
  api_url?: string
  model?: string
}

export const settingsApi = {
  getApiKey() {
    return get<ApiKeyStatus>('/api-keys')
  },
  saveApiKey(key: string, model?: string, apiUrl?: string) {
    return post<{ key: string }>('/api-keys', { key, model, api_url: apiUrl })
  },
  deleteApiKey() {
    return del<void>('/api-keys')
  },
}

// ========== 记忆系统 API ==========

export const memoryApi = {
  getRecentConversations(limit: number = 10) {
    return get<{ conversations: ApiConversation[]; total: number }>(`/memory/recent?limit=${limit}`)
  },
  /** v2.0: 获取用户画像 */
  getProfile() {
    return get<ApiUserProfile>('/memory/profile').then(res => {
      if (res.data) res.data = snakeToCamel(res.data)
      return res
    })
  },
  /** v2.0: 导出 Agent 信息包 */
  getInfoPackage() {
    return get<string>('/memory/info-package')
  },
  /** v2.0 Phase 2: 校正标签 */
  correctTag(params: { tagType: string; tagName: string; correction: string; updatedTag?: string; reason?: string }) {
    return post<ApiUserProfile>('/memory/profile/tags/correct', params)
  },
  /** v2.0 Phase 4: 导入信息包 */
  importInfoPackage(infoPackageJson: string) {
    return post<ApiUserProfile>('/memory/info-package/import', { info_package: infoPackageJson })
  },
}