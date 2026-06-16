"use client"

import { AppLayout } from "@/components/app-layout"
import { Clock, Play, Pause, RotateCcw, CheckCircle, ListTodo, BarChart3, Zap, LoaderCircle, Kanban } from "lucide-react"
import { useState, useEffect, useRef, useCallback } from "react"
import { timerApi, todoApi, type ActiveTimer, type TodayData } from "@/lib/api"
import { useAuthStore } from "@/lib/store"

export default function TimerPage() {
  const { restoreSession, isLoggedIn } = useAuthStore()

  // 番茄钟状态
  const [timer, setTimer] = useState<ActiveTimer | null>(null)
  const [remaining, setRemaining] = useState(0)
  const [loading, setLoading] = useState(true)
  const [today, setToday] = useState<TodayData | null>(null)

  // 开始表单
  const [taskName, setTaskName] = useState("")
  const [taskId, setTaskId] = useState("")
  const [duration, setDuration] = useState(25)
  const [customDuration, setCustomDuration] = useState("")
  const [showCustom, setShowCustom] = useState(false)
  const [showForm, setShowForm] = useState(false)
  const [planTasks, setPlanTasks] = useState<{ taskId: string; title: string; phaseName: string }[]>([])

  // 加载规划任务列表
  useEffect(() => {
    if (!isLoggedIn || !showForm) return
    const loadPlanTasks = async () => {
      try {
        const today = new Date().toISOString().substring(0, 10)
        const res = await todoApi.list({ source: "all", date: today })
        if (res.code === 200 && res.data) {
          const tasks: { taskId: string; title: string; phaseName: string }[] = []
          for (const todo of (res.data as any).todos || []) {
            tasks.push({ taskId: todo.plan_task_id || todo.todo_id || "", title: todo.title || "", phaseName: todo.stage || "" })
          }
          setPlanTasks(tasks)
        }
      } catch {
        // 静默失败
      }
    }
    loadPlanTasks()
  }, [isLoggedIn, showForm])

  const pollingRef = useRef<NodeJS.Timeout | null>(null)
  const actionRef = useRef(false) // 防止操作时的竞态

  // ========== 初始化 ==========

  useEffect(() => {
    restoreSession()
  }, [restoreSession])

  useEffect(() => {
    if (!isLoggedIn) return

    // 加载超时保护：5秒后不管结果都停止 loading
    const loadingTimeout = setTimeout(() => setLoading(false), 5000)

    // 先获取当前计时器状态（可能触发自动完成），完成后再获取今日统计数据
    fetchCurrent().finally(() => {
      clearTimeout(loadingTimeout)
      fetchToday()
    })

    pollingRef.current = setInterval(() => {
      if (!actionRef.current) {
        fetchCurrent()
      }
    }, 1000)

    return () => {
      if (pollingRef.current) clearInterval(pollingRef.current)
      clearTimeout(loadingTimeout)
    }
  }, [isLoggedIn])

  // ========== 数据获取 ==========

  const fetchCurrent = useCallback(async () => {
    const res = await timerApi.getCurrent()
    if (res.code === 200 && res.data) {
      setTimer(res.data)
      setRemaining(res.data.remaining_seconds)
    } else {
      setTimer(null)
      setRemaining(0)
    }
    setLoading(false)
  }, [])

  const fetchToday = useCallback(async () => {
    const res = await timerApi.getToday()
    if (res.code === 200 && res.data) {
      setToday(res.data)
    }
  }, [])

  // 页面可见时更新倒计时（本地平滑递减）
  useEffect(() => {
    if (!timer || timer.status !== "running") return

    const interval = setInterval(() => {
      setRemaining((prev) => {
        if (prev <= 1) {
          // 时间到了，重新查服务端确认，并刷新今日统计数据
          fetchCurrent().then(() => fetchToday())
          return 0
        }
        return prev - 1
      })
    }, 1000)

    return () => clearInterval(interval)
  }, [timer?.timer_id, timer?.status])

  // 页面可见性变化时刷新数据（从其他页面切回时更新统计）
  useEffect(() => {
    const handleVisibilityChange = async () => {
      if (document.visibilityState === "visible" && isLoggedIn) {
        await fetchCurrent()
        await fetchToday()
      }
    }

    document.addEventListener("visibilitychange", handleVisibilityChange)
    return () => document.removeEventListener("visibilitychange", handleVisibilityChange)
  }, [isLoggedIn])

  // ========== 操作 ==========

  const handleStart = async () => {
    actionRef.current = true
    // 无任务名称时自动填充默认名称，确保控件能正常工作
    const finalTaskName = taskName.trim() || (taskId ? planTasks.find(t => t.taskId === taskId)?.title : "专注学习")
    const res = await timerApi.start({
      task_name: finalTaskName,
      task_id: taskId || undefined,
      duration_minutes: duration,
    })
    actionRef.current = false
    if (res.code === 200 && res.data) {
      setTimer(res.data)
      setRemaining(res.data.remaining_seconds)
      setShowForm(false)
    } else {
      alert(res.message || "启动失败")
    }
  }

  const handlePause = async () => {
    if (!timer) return
    actionRef.current = true
    const res = await timerApi.pause(timer.timer_id)
    actionRef.current = false
    if (res.code === 200 && res.data) {
      setTimer(res.data)
      setRemaining(res.data.remaining_seconds)
    }
  }

  const handleResume = async () => {
    if (!timer) return
    actionRef.current = true
    const res = await timerApi.resume(timer.timer_id)
    actionRef.current = false
    if (res.code === 200 && res.data) {
      setTimer(res.data)
      setRemaining(res.data.remaining_seconds)
    }
  }

  const handleComplete = async () => {
    if (!timer) return
    actionRef.current = true
    const res = await timerApi.complete(timer.timer_id)
    actionRef.current = false
    if (res.code === 200) {
      setTimer(null)
      setRemaining(0)
      setTaskName("")
      fetchToday()
    }
  }

  const handleReset = () => {
    setTimer(null)
    setRemaining(0)
    setTaskName("")
    setDuration(25)
  }

  /** 中断/取消番茄钟（调用 complete 后端标记为 interrupted） */
  const handleCancel = async () => {
    if (!timer) return
    actionRef.current = true
    await timerApi.complete(timer.timer_id)
    actionRef.current = false
    setTimer(null)
    setRemaining(0)
    setTaskName("")
    setDuration(25)
    fetchToday()
  }

  // ========== 工具函数 ==========

  const formatTime = (seconds: number) => {
    if (seconds <= 0) return "00:00"
    const m = Math.floor(seconds / 60)
    const s = seconds % 60
    return `${m.toString().padStart(2, "0")}:${s.toString().padStart(2, "0")}`
  }

  const completedCount = today?.summary.completed_count ?? 0
  const totalMinutes = today?.summary.total_minutes ?? 0
  const streakCount = today?.summary.streak_count ?? 0

  // ========== 渲染 ==========

  if (!isLoggedIn) {
    return (
      <AppLayout>
        <div className="p-6 max-w-3xl mx-auto text-center py-20">
          <Clock className="h-12 w-12 mx-auto mb-4 text-muted-foreground" />
          <h2 className="text-lg font-semibold mb-2">请先登录</h2>
          <p className="text-sm text-muted-foreground">登录后即可使用番茄钟功能</p>
        </div>
      </AppLayout>
    )
  }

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
            <div className="text-xl font-bold">{totalMinutes} 分钟</div>
          </div>
          <div className="p-3 rounded-lg border border-border bg-card">
            <div className="flex items-center gap-2 text-sm text-muted-foreground mb-1">
              <Zap className="h-3 w-3" />
              <span>连续完成</span>
            </div>
            <div className="text-xl font-bold">{streakCount} 个</div>
          </div>
        </div>

        {/* Timer + Controls */}
        <div className="grid grid-cols-1 md:grid-cols-2 gap-6 mb-8">
          {/* Timer Display */}
          <div className="p-8 rounded-xl border border-border bg-card text-center">
            {loading ? (
              <div className="py-8 flex items-center justify-center">
                <LoaderCircle className="h-6 w-6 animate-spin" />
              </div>
            ) : (
              <>
                <div className="text-5xl font-bold mb-6 font-mono tracking-wider">
                  {formatTime(timer ? remaining : duration * 60)}
                </div>
                {timer && timer.task_name && (
                  <p className="text-sm text-muted-foreground mb-4">{timer.task_name}</p>
                )}
                <div className="flex items-center justify-center gap-3">
                  {timer ? (
                    // 有活跃番茄钟 — 纯图标按钮，统一大小
                    <>
                      {timer.status === "running" && (
                        <>
                          <button
                            onClick={handlePause}
                            className="p-3 rounded-lg bg-yellow-500 text-white hover:bg-yellow-600 transition-colors"
                            title="暂停"
                          >
                            <Pause className="h-4 w-4" />
                          </button>
                          <button
                            onClick={handleComplete}
                            className="p-3 rounded-lg bg-green-600 text-white hover:bg-green-700 transition-colors"
                            title="完成"
                          >
                            <CheckCircle className="h-4 w-4" />
                          </button>
                          <button onClick={handleCancel} className="p-3 rounded-lg border border-red-200 text-red-500 hover:bg-red-50 transition-colors" title="取消计时">
                            ✕
                          </button>
                        </>
                      )}
                      {timer.status === "paused" && (
                        <>
                          <button
                            onClick={handleResume}
                            className="p-3 rounded-lg bg-primary text-primary-foreground hover:bg-primary/90 transition-colors"
                            title="继续"
                          >
                            <Play className="h-4 w-4" />
                          </button>
                          <button
                            onClick={handleComplete}
                            className="p-3 rounded-lg bg-green-600 text-white hover:bg-green-700 transition-colors"
                            title="完成"
                          >
                            <CheckCircle className="h-4 w-4" />
                          </button>
                        </>
                      )}
                      <button
                        onClick={handleReset}
                        className="p-3 rounded-lg border border-border hover:bg-muted transition-colors"
                        title="重置"
                      >
                        <RotateCcw className="h-4 w-4" />
                      </button>
                    </>
                  ) : !showForm ? (
                    // 无活跃番茄钟，显示"开始专注"按钮
                    <button
                      onClick={() => setShowForm(true)}
                      className="flex items-center gap-2 px-6 py-3 rounded-lg bg-primary text-primary-foreground hover:bg-primary/90 transition-colors"
                    >
                      <Play className="h-4 w-4" />
                      <span>开始专注</span>
                    </button>
                  ) : null}
                </div>
              </>
            )}
          </div>

          {/* Start Form / Task Info */}
          <div className="p-5 rounded-xl border border-border bg-card">
            {showForm && !timer ? (
              <div>
                <label className="text-sm font-medium mb-3 block flex items-center gap-2">
                  <Kanban className="h-4 w-4" />
                  关联规划任务
                </label>
                <select
                  value={taskId}
                  onChange={(e) => {
                    const selected = planTasks.find((t) => t.taskId === e.target.value)
                    setTaskId(e.target.value)
                    if (selected) setTaskName(selected.title)
                  }}
                  className="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-4"
                >
                  <option value="">无关联（手动输入）</option>
                  {planTasks.map((t) => (
                    <option key={t.taskId} value={t.taskId}>{t.title} ({t.phaseName})</option>
                  ))}
                </select>

                <label className="text-sm font-medium mb-3 block flex items-center gap-2">
                  <ListTodo className="h-4 w-4" />
                  任务名称
                </label>
                <input
                  type="text"
                  placeholder={taskId ? planTasks.find((t) => t.taskId === taskId)?.title || "学习内容" : "学习内容（选填）"}
                  value={taskName}
                  onChange={(e) => setTaskName(e.target.value)}
                  className="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-3"
                />
                <label className="text-sm font-medium mb-2 block">时长（分钟）</label>
                <div className="flex flex-wrap gap-2 mb-2">
                  {[15, 25, 30, 45, 60].map((m) => (
                    <button
                      key={m}
                      onClick={() => { setDuration(m); setShowCustom(false); setCustomDuration("") }}
                      className={`px-3 py-1.5 rounded-md text-sm border transition-colors ${
                        duration === m && !showCustom
                          ? "bg-primary text-primary-foreground border-primary"
                          : "border-border hover:bg-muted"
                      }`}
                    >
                      {m}分
                    </button>
                  ))}
                  <button
                    onClick={() => { setShowCustom(true); setCustomDuration("") }}
                    className={`px-3 py-1.5 rounded-md text-sm border transition-colors ${
                      showCustom ? "bg-primary text-primary-foreground border-primary" : "border-border hover:bg-muted"
                    }`}
                  >
                    自定义
                  </button>
                </div>
                {showCustom && (
                  <input
                    type="number"
                    min={1}
                    max={999}
                    value={customDuration}
                    onChange={(e) => {
                      const val = e.target.value
                      setCustomDuration(val)
                      const num = parseInt(val)
                      if (num > 0 && num <= 999) setDuration(num)
                    }}
                    placeholder="输入分钟数（1-999）"
                    className="w-full px-3 py-1.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-2"
                  />
                )}
                <div className="flex gap-2">
                  <button
                    onClick={handleStart}
                    className="flex items-center gap-2 px-4 py-2.5 rounded-lg bg-primary text-primary-foreground hover:bg-primary/90 transition-colors text-sm"
                  >
                    <Play className="h-4 w-4" />
                    <span>开始 {duration}分钟</span>
                  </button>
                  <button
                    onClick={() => setShowForm(false)}
                    className="px-4 py-2.5 rounded-lg border border-border hover:bg-muted transition-colors text-sm"
                  >
                    取消
                  </button>
                </div>
              </div>
            ) : timer && timer.task_name ? (
              <div>
                <label className="text-sm font-medium mb-3 block flex items-center gap-2">
                  <ListTodo className="h-4 w-4" />
                  当前专注
                </label>
                <div className="p-3 rounded-md bg-primary/5 border border-primary/10">
                  <p className="text-xs text-muted-foreground">任务</p>
                  <p className="text-sm font-medium">{timer.task_name}</p>
                  {timer.tag && (
                    <span className="inline-block mt-1 text-xs px-2 py-0.5 rounded-full bg-muted">
                      {timer.tag}
                    </span>
                  )}
                </div>
              </div>
            ) : (
              <div className="text-center py-8 text-muted-foreground">
                <ListTodo className="h-8 w-8 mx-auto mb-2 opacity-50" />
                <p className="text-sm">点击「开始专注」开始计时</p>
              </div>
            )}
          </div>
        </div>

        {/* Session History */}
        <div>
          <div className="flex items-center justify-between mb-3">
            <h2 className="text-sm font-medium">今日记录</h2>
            <span className="text-xs text-muted-foreground">
              共 {today?.sessions.length ?? 0} 条
            </span>
          </div>
          <div className="space-y-2">
            {!today || today.sessions.length === 0 ? (
              <div className="text-center py-8 text-muted-foreground">
                <Clock className="h-8 w-8 mx-auto mb-2 opacity-50" />
                <p className="text-sm">暂无今日记录</p>
              </div>
            ) : (
              today.sessions.map((session) => (
                <div
                  key={session.record_id}
                  className="flex items-center justify-between p-3 rounded-md border border-border bg-card"
                >
                  <div className="flex items-center gap-3">
                    <div
                      className={
                        "p-1 rounded " +
                        (session.status === "completed" ? "bg-green-500/10" : "bg-yellow-500/10")
                      }
                    >
                      {session.status === "completed" ? (
                        <CheckCircle className="h-3 w-3 text-green-600" />
                      ) : (
                        <Clock className="h-3 w-3 text-yellow-600" />
                      )}
                    </div>
                    <div>
                      <p className="text-sm font-medium">{session.task_name || "未命名任务"}</p>
                      <p className="text-xs text-muted-foreground mt-0.5">
                        {session.completed_at
                          ? new Date(session.completed_at).toLocaleTimeString("zh-CN", {
                              hour: "2-digit",
                              minute: "2-digit",
                            })
                          : ""}
                      </p>
                    </div>
                  </div>
                  <div className="flex items-center gap-2">
                    <span className="text-sm text-muted-foreground">
                      {formatTime(session.duration_seconds)}
                    </span>
                    <span
                      className={
                        "px-2 py-0.5 rounded text-xs " +
                        (session.status === "completed"
                          ? "bg-green-500/10 text-green-600"
                          : "bg-yellow-500/10 text-yellow-600")
                      }
                    >
                      {session.status === "completed" ? "完成" : "中断"}
                    </span>
                  </div>
                </div>
              ))
            )}
          </div>
        </div>
      </div>
    </AppLayout>
  )
}
