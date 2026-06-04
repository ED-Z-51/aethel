"use client"

import { AppLayout } from "@/components/app-layout"
import { Clock, Play, Pause, RotateCcw } from "lucide-react"
import { useState } from "react"

export default function TimerPage() {
  const [isRunning, setIsRunning] = useState(false)
  const [time, setTime] = useState(25 * 60) // 25 minutes

  const toggleTimer = () => {
    setIsRunning(!isRunning)
  }

  const resetTimer = () => {
    setIsRunning(false)
    setTime(25 * 60)
  }

  const formatTime = (seconds: number) => {
    const mins = Math.floor(seconds / 60)
    const secs = seconds % 60
    return `${mins.toString().padStart(2, "0")}:${secs.toString().padStart(2, "0")}`
  }

  return (
    <AppLayout>
      <div className="p-6">
        {/* Header */}
        <div className="mb-8">
          <div className="flex items-center gap-2 mb-1">
            <Clock className="h-5 w-5" />
            <h1 className="text-xl font-semibold">番茄钟</h1>
          </div>
          <p className="text-sm text-muted-foreground">专注计时，自动记录学习数据</p>
        </div>

        {/* Timer Display */}
        <div className="max-w-md mx-auto mb-8">
          <div className="p-8 rounded-xl border border-border bg-card text-center">
            <div className="text-6xl font-bold mb-6 font-mono">
              {formatTime(time)}
            </div>
            <div className="flex items-center justify-center gap-3">
              <button
                onClick={toggleTimer}
                className="flex items-center gap-2 px-6 py-3 rounded-lg bg-primary text-primary-foreground hover:bg-primary/90 transition-colors"
              >
                {isRunning ? (
                  <>
                    <Pause className="h-4 w-4" />
                    <span>暂停</span>
                  </>
                ) : (
                  <>
                    <Play className="h-4 w-4" />
                    <span>开始</span>
                  </>
                )}
              </button>
              <button
                onClick={resetTimer}
                className="p-3 rounded-lg border border-border hover:bg-muted transition-colors"
              >
                <RotateCcw className="h-4 w-4" />
              </button>
            </div>
          </div>
        </div>

        {/* Task Selection */}
        <div className="max-w-md mx-auto mb-8">
          <label className="text-sm font-medium mb-2 block">关联任务</label>
          <select className="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring">
            <option>选择待办任务...</option>
            <option>心理学基础理论复习</option>
            <option>实验心理学精读</option>
            <option>统计心理学专项训练</option>
          </select>
        </div>

        {/* Recent Sessions */}
        <div className="max-w-md mx-auto">
          <h2 className="text-sm font-medium mb-3">今日记录</h2>
          <div className="space-y-2">
            {[
              { task: "心理学基础理论复习", duration: "25:00", status: "completed" },
              { task: "实验心理学精读", duration: "25:00", status: "completed" },
              { task: "统计心理学专项训练", duration: "18:30", status: "interrupted" },
            ].map((session, index) => (
              <div
                key={index}
                className="flex items-center justify-between p-3 rounded-md border border-border bg-card"
              >
                <div>
                  <p className="text-sm font-medium">{session.task}</p>
                  <p className="text-xs text-muted-foreground mt-0.5">
                    {session.duration}
                  </p>
                </div>
                <div
                  className={`px-2 py-1 rounded text-xs ${
                    session.status === "completed"
                      ? "bg-green-500/10 text-green-600"
                      : "bg-yellow-500/10 text-yellow-600"
                  }`}
                >
                  {session.status === "completed" ? "已完成" : "已中断"}
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>
    </AppLayout>
  )
}