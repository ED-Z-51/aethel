export interface User {
  id: string
  email: string
  name: string
}

export interface Plan {
  id: string
  userId: string
  goal: string
  stages: PlanStage[]
  createdAt: string
  updatedAt: string
}

export interface PlanStage {
  id: string
  name: string
  description: string
  startDate: string
  endDate: string
  tasks: Task[]
  /** v2.2: 阶段目标列表 */
  goals?: Goal[]
  /** v2.2: 重要节点列表 */
  milestones?: Milestone[]
  /** v2.2: 阶段状态 */
  status?: string
  /** v2.2: 阶段进度 */
  progress?: number
}

export interface Goal {
  taskId: string
  title: string
  type: string
  taskCategory: string
  completed: boolean
}

export interface Milestone {
  taskId: string
  title: string
  type: string
  taskCategory: string
  milestoneDate: string
  completed: boolean
}

export interface Task {
  id: string
  title: string
  description: string
  completed: boolean
  priority: 'low' | 'medium' | 'high'
  /** v2.2: 任务分类标记 */
  taskCategory?: string
  estimatedMinutes?: number
  estimatedTime: number
}

export interface Agent {
  id: string
  name: string
  role: string
  type: 'planning' | 'custom'
  linkedToMainGoal: boolean
  createdAt: string
}

export interface TimerSession {
  id: string
  taskId: string
  startTime: string
  endTime?: string
  duration?: number
  completed: boolean
}

export interface DailyReport {
  id: string
  date: string
  plannedTasks: Task[]
  completedTasks: Task[]
  aiInsights: string
  suggestions: string[]
}

export interface Message {
  id: string
  role: 'user' | 'assistant'
  content: string
  timestamp: string
  agentId: string
}

// ========== 规划调整相关类型 ==========

export type AdjustmentStatus = 'pending' | 'accepted' | 'rejected' | 'modified' | 'manual'

export interface PlanAdjustment {
  id: string
  planId: string
  reason: string
  suggestedChanges: AdjustmentChange[]
  aiReasoning: string
  intentionTag?: string         // AI推测的意图标签
  intentionConfirmed?: boolean  // 用户是否确认了意图
  status: AdjustmentStatus
  createdAt: string
}

export interface AdjustmentChange {
  type: 'reduce_task' | 'extend_phase' | 'add_task' | 'reschedule' | 'other'
  phaseId: string
  taskId?: string
  description: string
  newValue: Record<string, any>
}

export interface IntentionSuggestion {
  tag: string                    // 意图标签
  question: string              // 向用户确认的问题
  details: string               // 推测依据
}

// ========== 看板仪表盘类型 ==========

export interface DashboardMetrics {
  todayTasks: { total: number; completed: number }
  completionRate: number
  focusMinutes: number
  streakDays: number
  weeklyTrend: { date: string; rate: number }[]
  phaseProgress: { name: string; progress: number; start: string; end: string }
  recentAdjustments: PlanAdjustment[]
  // 图表相关（由前端转换生成）
  tagsDistribution?: { name: string; value: number }[]
  dailyCompletion30d?: { date: string; rate: number }[]
  phases?: { name: string; progress: number; start: string; end: string }[]
}

// ========== 冷启动引导类型 ==========

export type OnboardingPath = 'socratic' | 'quick' | null

export interface ColdStartInput {
  goal: string
  durationWeeks: number
  dailyHours: number
  currentLevel: string
}

export interface SocraticStep {
  question: string
  hint: string
  field: keyof ColdStartInput
  type: 'text' | 'number' | 'textarea'
}

// ========== API 原始类型（snake_case，api.ts 内部使用） ==========

export interface ApiChatResponse {
  reply: string
  has_profile: boolean
  hint: string | null
  conversation_id: string
}

export interface ApiPlan {
  plan_id: string
  user_id: string
  goal: string
  duration_weeks?: number
  daily_hours?: number
  current_level?: string
  status: 'active' | 'paused' | 'completed'
  version: string
  phases: ApiPlanPhase[]
  version_history?: { version: string; updated_at: string; description: string }[]
  created_at: string
  updated_at: string
}

export interface ApiPlanPhase {
  phase_id: string
  plan_id: string
  name: string
  description?: string
  week_start: number
  week_end: number
  start_date?: string
  end_date?: string
  progress: number
}

export interface ApiGeneratePlanResponse {
  plan_id: string
  goal: string
  status: string
  phases: ApiPlanPhase[]
  created_at: string
}

export interface ApiAdjustment {
  adjustment_id: string
  plan_id: string
  reason: string
  suggested_changes: any[]
  ai_reasoning: string
  intention_tag?: string
  intention_confirmed?: boolean
  status: string
  created_at: string
}

export interface ApiDashboardMetrics {
  today_tasks: { total: number; completed: number }
  completion_rate: number
  focus_minutes: number
  streak_days: number
  weekly_trend: { date: string; rate: number }[]
  phase_progress: { name: string; progress: number; start: string; end: string }
  recent_adjustments: ApiAdjustment[]
}

export interface ApiDailyReport {
  date: string
  stats: { completion_rate: number; focus_minutes: number; streak_days: number; adoption_rate: number }
  ai_insights: { strengths: { title: string; description: string }[]; risks: { title: string; description: string }[] }
  adjustment_patterns: { tag: string; count: number; trend: string; description: string }[]
  suggestions: string[]
}

export interface ApiDailyTaskItem {
  /** Fix 5: 统一字段 — 所有项均有 id（todo 用 todo_id, daily_recurring 用 plan_task_id） */
  id: string
  plan_task_id: string
  title: string
  completed: boolean
  /** 任务来源（daily_recurring / manual / planning） */
  source: string
  /** 来源阶段名称 */
  phase_name: string
  /** 预计时长（分钟），todo 项可能为 null */
  estimated_minutes?: number | null
}

export interface ApiCalendarMilestone {
  date: string
  title: string
  description: string
  type?: "exam" | "transition" | "plan"
  /** v2.2: 是否高亮显示 */
  highlighted?: boolean
  /** v2.2: 高亮颜色 */
  color?: string
  /** v2.2: 所属阶段名 */
  phase_name?: string
}

export interface ApiDailyTaskDay {
  date: string
  completed: number
  total: number
  items: ApiDailyTaskItem[]
  /** v2.2: 该日是否有里程碑 */
  milestone_highlight?: boolean
  /** v2.2: 里程碑标题 */
  milestone_title?: string
}

export interface ApiCalendarData {
  phases: { phase_id: string; name: string; start_date: string; end_date: string; progress: number; task_completion: { total: number; completed: number } }[]
  milestones: ApiCalendarMilestone[]
  daily_tasks: ApiDailyTaskDay[]
}

/** 用户画像（来自 GET /api/memory/profile） */
export interface ApiUserProfile {
  profileId: string
  userId: string
  goal: string
  targetSchool: string | null
  targetMajor: string | null
  examSubjects: string | null
  background: string | null
  strengthTags: string | null
  weaknessTags: string | null
  currentPhase: string | null
  dailyCapacity: number | null
  strategyNotes: string | null
  riskFactors: string | null
  summary: string | null
  changeLog: string | null
  version: string
  lastUpdated: string | null
  createdAt: string
}

export interface ApiConversation {
  conversation_id: string
  created_at: string
  messages: { role: string; content: string }[]
}

export interface ApiAgent {
  agent_id: string
  user_id: string
  name: string
  role: string
  description?: string
  type: 'planning' | 'custom'
  linked_to_main_goal: boolean
  status: 'active' | 'inactive'
  created_at: string
}