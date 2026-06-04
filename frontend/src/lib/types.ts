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
}

export interface Task {
  id: string
  title: string
  description: string
  completed: boolean
  priority: 'low' | 'medium' | 'high'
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

export type AdjustmentStatus = 'pending' | 'accepted' | 'rejected' | 'modified'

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