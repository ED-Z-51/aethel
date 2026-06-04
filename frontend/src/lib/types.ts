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