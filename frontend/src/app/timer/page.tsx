"use client"

import { AppLayout } from "@/components/app-layout"
import { Clock, Play, Pause, RotateCcw, CheckCircle, ListTodo, BarChart3, Zap } from "lucide-react"
import { useState, useEffect, useRef } from "react"

interface TodoTask {
  id: number
  title: string
  stage: string
}

interface Session {
  task: string
  duration: string
  durationSeconds: number
  status: "completed" | "interrupted"
  timestamp: string
}

export default function TimerPage() {
  const [isRunning, setIsRunning] = useState(false)
  const [time, setTime] = useState(25 * 60)
  const [selectedTask, setSelectedTask] = useState("")
  const [sessions, setSessions] = useState<Session[]>([
    { task: "心理学基础理论复习", duration: "25:00", durationSeconds: 1500, status: "completed", timestamp: "09:30" },
    { task: "实验心理学精读", duration: "25:00", durationSeconds: 1500, status: "completed", timestamp: "10:15" },
    { task: "统计心理学专项训练", duration: "18:30", durationSeconds: 1110, status: "interrupted", timestamp: "11:00" },
  ])
  const intervalRef = useRef<NodeJS.Timeout | null>(null)

  const todoTasks: TodoTask[] = [
    { id: 1, title: "心理学基础理论复习", stage: "第一阶段" },
    { id: 2, title: "实验心理学精读", stage: "第一阶段" },
    { id: 3, title: "统计心理学专项训练", stage: "第一阶段" },
    { id: 4, title: "测量心理学知识梳理", stage: "第一阶段" },
    { id: 5, title: "历年真题第1套", stage: "第二阶段" },
  ]

  useEffect(() => {
    if (isRunning) {
      intervalRef.current = setInterval(() => {
        setTime((prev) => {
          if (prev <= 1) {
            handleTimerComplete()
            return 25 * 60
          }
          return prev - 1
        })
      }, 1000)
    }
    return () => {
      if (intervalRef.current) clearInterval(intervalRef.current)
    }
  }, [isRunning])

  const handleTimerComplete = () => {
    setIsRunning(false)
    if (selectedTask) {
      const newSession: Session = {
        task: selectedTask,
        duration: formatTime(0),
        durationSeconds: 25 * 60,
        status: "completed",
        timestamp: new Date().toLocaleTimeString("zh-CN", { hour: "2-digit", minute: "2-digit" }),
      }
      setSessions([newSession, ...sessions])
    }
    if (intervalRef.current) clearInterval(intervalRef.current)
  }

  const toggleTimer = () => {
    if (!isRunning && time === 25 * 60 && !selectedTask) {
      alert("请先选择关联任务")
      return
    }
    setIsRunning(!isRunning)
  }

  const resetTimer = () => {
    setIsRunning(false)
    setTime(25 * 60)
    if (intervalRef.current) clearInterval(intervalRef.current)
  }

  const formatTime = (seconds: number) => {
    const mins = Math.floor(seconds / 60)
    const secs = seconds % 60
    return `${mins.toString().padStart(2, "0")}:${secs.toString().padStart(2, "0")}`
  }

  const completedCount = sessions.filter((s) => s.status === "completed").length
  const totalMinutes = sessions
    .filter((s) => s.status === "completed")
    .reduce((sum, s) => sum + s.durationSeconds, 0) / 60

  return (
    <AppLayout>
      <div className="p-6 max-w-3xl mx-auto">
        {/* Header */}
        <div className="mb-6">
          <div className="flex items-center gap-2 mb-1">
            <Clock className="h-5 w-5" />
            <h1 className="text-xl font-semibold">番茄钟</h1>
          </div>
          <p className="text-sm text-muted-foreground">专注计时，自动记录学习数据</p>
        </div>

        {/* Today Stats */}
        <div className="grid grid-cols-3 gap-3 mb-6">
          <div className="p-3 rounded-lg border border-border bg-card">
            <div className="flex items-center gap-2 text-sm text-muted-foreground mb-1">
              <CheckCircle className="h-3 w-3" />
              <span>完成番茄</span>
            </div>
            <div className="text-xl font-bold">{completedCount} 个</div>
          </div>
          <div className="p-3 rounded-lg border border-border bg-card">
            <div className="flex items-center gap-2 text-sm text-muted-foreground mb-1">
              <BarChart3 className="h-3 w-3" />
              <span>专注时长</span>
            </div>
            <div className="text-xl font-bold">{Math.round(totalMinutes)} 分钟</div>
          </div>
          <div className="p-3 rounded-lg border border-border bg-card">
            <div className="flex items-center gap-2 text-sm text-muted-foreground mb-1">
              <Zap className="h-3 w-3" />
              <span>当前连续</span>
            </div>
            <div className="text-xl font-bold">{completedCount > 0 ? completedCount : 0} 个</div>
          </div>
        </div>

        {/* Timer + Task */}
        <div className="grid grid-cols-1 md:grid-cols-2 gap-6 mb-8">
          {/* Timer Display */}
          <div className="p-8 rounded-xl border border-border bg-card text-center">
            <div className="text-5xl font-bold mb-6 font-mono tracking-wider">
              {formatTime(time)}
            </div>
            <div className="flex items-center justify-center gap-3">
              <button
                onClick={toggleTimer}
                className="flex items-center gap-2 px-6 py-3 rounded-lg bg-primary text-primary-foreground hover:bg-primary/90 transition-colors"
              >
                {isRunning ? (
                  <><Pause className="h-4 w-4" /><span>暂停</span></>
                ) : (
                  <><Play className="h-4 w-4" /><span>开始</span></>
                )}
              </button>
              <button onClick={resetTimer} className="p-3 rounded-lg border border-border hover:bg-muted transition-colors">
                <RotateCcw className="h-4 w-4" />
              </button>
            </div>
          </div>

          {/* Task Selector */}
          <div className="p-5 rounded-xl border border-border bg-card">
            <label className="text-sm font-medium mb-3 block flex items-center gap-2">
              <ListTodo className="h-4 w-4" />
              关联任务
            </label>
            <select
              value={selectedTask}
              onChange={(e) => setSelectedTask(e.target.value)}
              className="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-3"
            >
              <option value="">选择待办任务...</option>
              {todoTasks.map((task) => (
                <option key={task.id} value={task.title}>
                  {task.title} ({task.stage})
                </option>
              ))}
            </select>
            {selectedTask && (
              <div className="p-3 rounded-md bg-primary/5 border border-primary/10">
                <p className="text-xs text-muted-foreground">当前专注</p>
                <p className="text-sm font-medium">{selectedTask}</p>
              </div>
            )}
          </div>
        </div>

        {/* Session History */}
        <div>
          <div className="flex items-center justify-between mb-3">
            <h2 className="text-sm font-medium">今日记录</h2>
            <span className="text-xs text-muted-foreground">共 {sessions.length} 条</span>
          </div>
          <div className="space-y-2">
            {sessions.map((session, index) => (
              <div key={index} className="flex items-center justify-between p-3 rounded-md border border-border bg-card">
                <div className="flex items-center gap-3">
                  <div className={"p-1 rounded " + (session.status === "completed" ? "bg-green-500/10" : "bg-yellow-500/10")}>
                    {session.status === "completed" ? (
                      <CheckCircle className={"h-3 w-3 text-green-600"} />
                    ) : (
                      <Clock className={"h-3 w-3 text-yellow-600"} />
                    )}
                  </div>
                  <div>
                    <p className="text-sm font-medium">{session.task}</p>
                    <p className="text-xs text-muted-foreground mt-0.5">{session.timestamp}</p>
                  </div>
                </div>
                <div className="flex items-center gap-2">
                  <span className="text-sm text-muted-foreground">{session.duration}</span>
                  <span className={"px-2 py-0.5 rounded text-xs " + (session.status === "completed" ? "bg-green-500/10 text-green-600" : "bg-yellow-500/10 text-yellow-600")}>
                    {session.status === "completed" ? "完成" : "中断"}
                  </span>
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>
    </AppLayout>
  )
}