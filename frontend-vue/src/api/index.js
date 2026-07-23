// ========== Aethel 前端 API 调用层 ==========
const BASE_URL = "/api"

export function getToken() {
  if (typeof window !== "undefined") {
    return localStorage.getItem("aethel_token")
  }
  return null
}

export function setToken(token) {
  localStorage.setItem("aethel_token", token)
  document.cookie = "aethel_token=" + token + "; path=/; max-age=604800; SameSite=Lax"
}

export function clearToken() {
  localStorage.removeItem("aethel_token")
  localStorage.removeItem("aethel_user")
  localStorage.removeItem("aethel_current_conv")
  document.cookie = "aethel_token=; path=/; max-age=0"
}

export function isAuthenticated() {
  return !!getToken()
}

// ========== 通用请求方法 ==========
async function request(method, path, body, timeoutMs) {
  const headers = { "Content-Type": "application/json" }
  const token = getToken()
  if (token) headers["Authorization"] = "Bearer " + token

  const controller = new AbortController()
  let timeoutId = null
  if (timeoutMs) timeoutId = setTimeout(() => controller.abort(), timeoutMs)

  try {
    const res = await fetch(BASE_URL + path, {
      method,
      headers,
      body: body ? JSON.stringify(body) : undefined,
      signal: controller.signal,
    })
    if (timeoutId) clearTimeout(timeoutId)

    if (res.status === 401) {
      clearToken()
      if (typeof window !== "undefined" && !window.location.pathname.startsWith("/login")) {
        window.location.href = "/login"
      }
    }

    return await res.json()
  } catch (err) {
    if (timeoutId) clearTimeout(timeoutId)
    throw err
  }
}

function get(path) { return request("GET", path) }
function post(path, body, timeoutMs) { return request("POST", path, body, timeoutMs) }
function put(path, body) { return request("PUT", path, body) }
function patch(path, body) { return request("PATCH", path, body) }
function del(path) { return request("DELETE", path) }

// ========== 字段转换 ==========
function snakeToCamel(obj) {
  if (obj === null || obj === undefined) return obj
  if (Array.isArray(obj)) return obj.map(snakeToCamel)
  if (typeof obj !== "object" || obj instanceof Date) return obj
  const result = {}
  for (const [key, value] of Object.entries(obj)) {
    const camelKey = key.replace(/_([a-z])/g, (_, c) => c.toUpperCase())
    result[camelKey] = snakeToCamel(value)
  }
  return result
}

// ========== 认证 API ==========
export const authApi = {
  login(username, password) { return post("/auth/login", { username, password }) },
  register(username, password, email) { return post("/auth/register", { username, password, email }) },
}

// ========== 番茄钟 API ==========
export const timerApi = {
  start(params) { return post("/timer/start", params) },
  pause(timerId) { return post("/timer/pause", { timer_id: timerId }) },
  resume(timerId) { return post("/timer/resume", { timer_id: timerId }) },
  complete(timerId) { return post("/timer/complete", { timer_id: timerId }) },
  getCurrent() { return get("/timer/current") },
  getToday() { return get("/timer/today") },
}

// ========== 统计 API ==========
export const statsApi = {
  getSummary(period) { return get("/stats/summary?period=" + (period || "week")) },
}

// ========== Todo API ==========
export const todoApi = {
  list(params) {
    const query = new URLSearchParams()
    if (params?.status) query.set("status", params.status)
    if (params?.source) query.set("source", params.source)
    if (params?.date) query.set("date", params.date)
    const qs = query.toString()
    return get("/todos" + (qs ? "?" + qs : ""))
  },
  create(data) { return post("/todos", data) },
  complete(todoId) { return patch("/todos/" + todoId + "/complete") },
  delete(todoId) { return del("/todos/" + todoId) },
  update(todoId, data) { return put("/todos/" + todoId, data) },
  dailySummary(startDate, endDate) {
    const query = new URLSearchParams()
    if (startDate) query.set("start_date", startDate)
    if (endDate) query.set("end_date", endDate)
    const qs = query.toString()
    return get("/todos/daily-summary" + (qs ? "?" + qs : ""))
  },
}

// ========== 规划 Agent API ==========
export const agentApi = {
  chat(message, conversationId) {
    return post("/agent/chat", { message, conversation_id: conversationId }, 200000)
  },
  generatePlan(params) { return post("/agent/generate-plan", params) },
  generatePlanDraft(params) { return post("/agent/plan-draft", params) },
  checkDraft(params) { return post("/agent/check-draft", params) },
  extractPlan(conversationId) {
    return post("/agent/extract-plan", { conversation_id: conversationId }, 200000)
  },
  dailyReview() { return post("/agent/daily-review", {}, 200000) },
  processDailyReview(data) { return post("/agent/daily-review/process", data, 200000) },
  finalizeDailyReview(data) { return post("/agent/daily-review/finalize", data) },
  extractDailyReview(data) { return post("/agent/daily-review/extract", data, 200000) },
}

// ========== 规划管理 API ==========
export const planningApi = {
  async getCurrent() {
    const res = await get("/plans/current")
    if (res.data) res.data = snakeToCamel(res.data)
    return res
  },
  createPhase(data) {
    return post("/plans/phases", {
      plan_id: data.planId, name: data.name, description: data.description,
      week_start: data.weekStart, week_end: data.weekEnd,
      start_date: data.startDate, end_date: data.endDate, daily_hours: data.dailyHours,
    })
  },
  updatePhase(data) {
    return put("/plans/phases", {
      phase_id: data.phaseId, name: data.name, description: data.description,
      week_start: data.weekStart, week_end: data.weekEnd,
      start_date: data.startDate, end_date: data.endDate,
      status: data.status, daily_hours: data.dailyHours, progress: data.progress,
    })
  },
  deletePhase(phaseId) { return del("/plans/phases/" + phaseId) },
  createTask(data) {
    const body = {
      phase_id: data.phaseId, plan_id: data.planId, title: data.title,
      type: data.type || data.taskCategory || "daily", priority: data.priority,
      estimated_minutes: data.estimatedMinutes, task_category: data.taskCategory,
    }
    // v2.4: 重复周期
    if (data.repeatType) body.repeat_type = data.repeatType
    if (data.repeatConfig) body.repeat_config = data.repeatConfig
    // v2.4: 有效起始日期
    if (data.effectiveStartDate) body.effective_start_date = data.effectiveStartDate
    return post("/plans/tasks", body)
  },
  updateTask(data) {
    const body = {
      task_id: data.taskId, title: data.title, completed: data.completed,
      priority: data.priority, estimated_minutes: data.estimatedMinutes,
    }
    // v2.4: 重复周期
    if (data.repeatType) body.repeat_type = data.repeatType
    if (data.repeatConfig) body.repeat_config = data.repeatConfig
    return put("/plans/tasks", body)
  },
  deleteTask(taskId) { return del("/plans/tasks/" + taskId) },
}

// ========== 仪表盘 API ==========
export const dashboardApi = {
  async getMetrics() {
    const res = await get("/dashboard/metrics")
    if (res.data) res.data = snakeToCamel(res.data)
    return res
  },
}

// ========== 报告 API ==========
export const reportsApi = {
  getDaily(date) { return get("/reports/daily" + (date ? "?date=" + date : "")) },
  getPeriod(period) { return get("/reports/period?period=" + (period || "weekly")) },
  getZeroDays() { return get("/reports/zero-days") },
  getDailyHistory(limit) { return get("/reports/daily-history?limit=" + (limit || 30)) },
}

// ========== 日历 API ==========
export const calendarApi = {
  getPhases() { return get("/calendar/phases") },
  toggleCompletion(planTaskId, completed, completionDate) {
    return post("/calendar/completions", {
      plan_task_id: planTaskId, completed, completion_date: completionDate,
    })
  },
  ignoreDailyTask(planTaskId, date, scope) {
    return post("/calendar/ignore-daily-task", {
      plan_task_id: planTaskId, date, scope,
    })
  },
}

// ========== 定制 Agent API ==========
export const agentsApi = {
  list() { return get("/agents") },
  create(data) { return post("/agents", data) },
  setLinkStatus(agentId, linked) { return patch("/agents/" + agentId + "/link", { linked_to_main_goal: linked }) },
  update(agentId, data) { return put("/agents/" + agentId, data) },
  delete(agentId) { return del("/agents/" + agentId) },
  generateReport(agentId, reportType) {
    return post("/agents/reports/generate/" + agentId + (reportType ? "?reportType=" + reportType : ""))
  },
  syncReport(reportId) { return post("/agents/reports/sync/" + reportId) },
  deleteReport(reportId) { return del("/agents/reports/" + reportId) },
  getAllReports(limit) { return get("/agents/reports/all" + (limit ? "?limit=" + limit : "")) },
  getPendingReports() { return get("/agents/reports/pending") },
  getRecentReports(limit) { return get("/agents/reports/recent" + (limit ? "?limit=" + limit : "")) },
  getGreeting(agentId) { return get("/agents/" + agentId + "/greeting") },
  chat(agentId, message, conversationId) {
    return post("/agents/" + agentId + "/chat", { message, conversation_id: conversationId }, 120000)
  },
}

// ========== API Key 设置 API ==========
export const settingsApi = {
  getApiKey() { return get("/settings/api-key") },
  saveApiKey(key, model, apiUrl) { return post("/settings/api-key", { api_key: key, model, api_url: apiUrl }) },
  deleteApiKey() { return del("/settings/api-key") },
}

// ========== 记忆系统 API ==========
export const memoryApi = {
  getRecentConversations(limit) { return get("/memory/recent?limit=" + (limit || 10)) },
  async getProfile() {
    const res = await get("/memory/profile")
    if (res.data) res.data = snakeToCamel(res.data)
    return res
  },
  getInfoPackage() { return get("/memory/info-package") },
  correctTag(params) { return post("/memory/profile/tags/correct", params) },
  importInfoPackage(infoPackageJson) { return post("/memory/info-package/import", { info_package: infoPackageJson }) },
  updateProfile(data) { return put("/memory/profile", data) },
}
