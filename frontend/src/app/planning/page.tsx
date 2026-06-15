"use client"

import { useState, useEffect, useCallback, useRef } from "react"
import { AppLayout } from "@/components/app-layout"
import { Kanban, Plus, Check, Clock, History, RotateCcw, Trash2, X, Target, Calendar } from "lucide-react"
import { planningApi } from "@/lib/api"

interface GoalItem {
  taskId: string
  title: string
  type: string
  taskCategory: string
  completed: boolean
}

interface MilestoneItem {
  taskId: string
  title: string
  type: string
  taskCategory: string
  milestoneDate: string
  completed: boolean
}

interface TaskItem {
  title: string
  completed: boolean
  taskId: string
  estimatedMinutes?: number
  taskCategory?: string
}

interface StageDisplay {
  phaseId: string
  name: string
  startDate: string
  endDate: string
  dailyHours?: number
  progress: number
  status: "completed" | "active" | "pending"
  goals: GoalItem[]
  milestones: MilestoneItem[]
  tasks: TaskItem[]
}

export default function PlanningPage() {
  const [hasPlan, setHasPlan] = useState(false)
  const [planGoal, setPlanGoal] = useState("")
  const [planVersion, setPlanVersion] = useState("v1.0")
  const [planUpdatedAt, setPlanUpdatedAt] = useState("")
  const [stages, setStages] = useState<StageDisplay[]>([])
  const [showHistory, setShowHistory] = useState(false)
  const [versionHistory, setVersionHistory] = useState<{ version: string; updated_at: string; description: string }[]>([])
  const [loading, setLoading] = useState(true)
  const [editMode, setEditMode] = useState(false)
  const [showNewStage, setShowNewStage] = useState(false)
  const [newStageName, setNewStageName] = useState("")
  const [newStageStart, setNewStageStart] = useState("")
  const [newStageEnd, setNewStageEnd] = useState("")
  const [showNewTaskFor, setShowNewTaskFor] = useState<number | null>(null)
  const [newTaskTitle, setNewTaskTitle] = useState("")
  const [newTaskCategory, setNewTaskCategory] = useState<string>("daily_recurring")
  const [newItemIds, setNewItemIds] = useState<Set<string>>(new Set())
  const prevLoadedIdsRef = useRef<Set<string>>(new Set())

  // 加载当前规划
  const loadPlan = useCallback(async () => {
    try {
      const res = await planningApi.getCurrent()
      if (res.code === 200 && res.data) {
        const data = res.data as any
        setHasPlan(true)
        setPlanGoal(data.goal || "")
        setPlanVersion(data.version || "v1.0")
        setPlanUpdatedAt(data.updatedAt || "")

        // 转换 phases → stages（v2.2: 支持 goals + milestones + tasks 三类）
        const loadedStages: StageDisplay[] = (data.phases || []).map((phase: any) => ({
          phaseId: phase.phaseId || phase.phase_id || "",
          name: phase.name || "",
          startDate: phase.startDate || phase.start_date || "",
          endDate: phase.endDate || "",
          progress: phase.progress || 0,
          status: phase.status || "pending",
          dailyHours: phase.daily_hours || phase.dailyHours || undefined,
          goals: (phase.goals || []).map((g: any) => ({
            taskId: g.taskId || g.task_id || "",
            title: g.title || "",
            type: g.type || "",
            taskCategory: g.taskCategory || g.task_category || "phase_goal",
            completed: g.completed || false,
          })),
          milestones: (phase.milestones || []).map((m: any) => ({
            taskId: m.taskId || m.task_id || "",
            title: m.title || "",
            type: m.type || "",
            taskCategory: m.taskCategory || m.task_category || "milestone",
            milestoneDate: m.milestoneDate || m.milestone_date || "",
            completed: m.completed || false,
          })),
          tasks: (phase.tasks || []).map((task: any) => ({
            title: task.title || "",
            completed: task.completed || false,
            taskId: task.taskId || "",
            estimatedMinutes: task.estimatedMinutes,
            taskCategory: task.taskCategory || task.task_category || "",
          })),
        }))
        // 检测新增项（包括 goals + milestones）
        const currentIds = new Set<string>()
        loadedStages.forEach(s => {
          currentIds.add(s.phaseId)
          s.goals.forEach(g => currentIds.add(g.taskId))
          s.milestones.forEach(m => currentIds.add(m.taskId))
          s.tasks.forEach(t => currentIds.add(t.taskId))
        })
        const newFound: string[] = []
        currentIds.forEach(id => { if (!prevLoadedIdsRef.current.has(id) && id) newFound.push(id) })
        if (newFound.length > 0) setNewItemIds(prev => new Set([...prev, ...newFound]))
        prevLoadedIdsRef.current = currentIds

        setStages(loadedStages)

        if (data.versionHistory) {
          setVersionHistory(data.versionHistory)
        } else {
          setVersionHistory([{ version: data.version || "v1.0", updated_at: data.updatedAt || "", description: "当前版本" }])
        }
      } else {
        setHasPlan(false)
      }
    } catch {
      setHasPlan(false)
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { loadPlan() }, [loadPlan])

  // ===== 手动编辑 CRUD =====

  const getPlanId = async (): Promise<string | null> => {
    const res = await planningApi.getCurrent()
    if (res.code === 200 && res.data) return (res.data as any).planId || (res.data as any).id || null
    return null
  }

  const handleAddStage = async () => {
    if (!newStageName.trim()) return
    const planId = await getPlanId()
    if (!planId) { alert("无法获取规划ID"); return }
    try {
      const res = await planningApi.createPhase({
        planId, name: newStageName.trim(), weekStart: 1, weekEnd: 1,
        startDate: newStageStart || undefined, endDate: newStageEnd || undefined,
      })
      if (res.code !== 200) { alert(res.message || "新增阶段失败"); return }
      if (res.data) { const pid = (res.data as any).phase_id; if (pid) setNewItemIds(prev => new Set([...prev, pid])) }
      setShowNewStage(false); setNewStageName(""); setNewStageStart(""); setNewStageEnd("")
      await loadPlan()
    } catch { alert("新增阶段失败") }
  }

  const handleDeleteStage = async (phaseId: string) => {
    if (!confirm("确定删除此阶段？所有关联任务将被删除。")) return
    try {
      const res = await planningApi.deletePhase(phaseId)
      if (res.code !== 200) { alert(res.message || "删除阶段失败"); return }
      await loadPlan()
    } catch { alert("删除阶段失败") }
  }

  const handleAddTask = async (stageIndex: number) => {
    if (!newTaskTitle.trim()) return
    const stage = stages[stageIndex]
    if (!stage?.phaseId) { alert("无法获取阶段ID，请刷新后重试"); return }
    const planId = await getPlanId()
    if (!planId) { alert("无法获取规划ID"); return }
    try {
      const res = await planningApi.createTask({
        phaseId: stage.phaseId, planId, title: newTaskTitle.trim(),
        taskCategory: newTaskCategory,
      })
      if (res.code !== 200) { alert(res.message || "新增任务失败"); return }
      if (res.data) { const tid = (res.data as any).task_id; if (tid) setNewItemIds(prev => new Set([...prev, tid])) }
      setShowNewTaskFor(null); setNewTaskTitle(""); setNewTaskCategory("daily_recurring")
      await loadPlan()
    } catch { alert("新增任务失败") }
  }

  const handleDeleteTask = async (taskId: string) => {
    if (!confirm("确定删除此任务？")) return
    try { const res = await planningApi.deleteTask(taskId); if (res.code !== 200) { alert(res.message || "删除任务失败"); return }; await loadPlan() } catch { alert("删除任务失败") }
  }

  const handleSavePhaseEdit = async (phaseId: string, name: string, startDate: string, endDate: string, status?: string, dailyHours?: number) => {
    try {
      const res = await planningApi.updatePhase({ phaseId, name: name || undefined, startDate: startDate || undefined, endDate: endDate || undefined, status, dailyHours })
      if (res.code !== 200) throw new Error(res.message)
    } catch { /* 静默 */ }
  }

  const formatDate = (dateStr: string) => {
    if (!dateStr) return ""
    const d = new Date(dateStr)
    return `${d.getFullYear()}.${String(d.getMonth() + 1).padStart(2, "0")}.${String(d.getDate()).padStart(2, "0")}`
  }

  const getStatusBadge = (status: string) => {
    switch (status) {
      case "completed":
        return <span className="flex items-center gap-1 text-xs text-green-600 bg-green-500/10 px-2 py-0.5 rounded-full"><Check className="h-3 w-3" />已完成</span>
      case "active":
        return <span className="flex items-center gap-1 text-xs text-blue-600 bg-blue-500/10 px-2 py-0.5 rounded-full"><div className="w-1.5 h-1.5 rounded-full bg-blue-600 animate-pulse" />进行中</span>
      case "pending":
        return <span className="flex items-center gap-1 text-xs text-muted-foreground bg-muted px-2 py-0.5 rounded-full">待开始</span>
      default:
        return null
    }
  }

  // 加载中
  if (loading) {
    return (
      <AppLayout>
        <div className="flex items-center justify-center min-h-[60vh]">
          <div className="animate-spin h-8 w-8 border-4 border-primary border-t-transparent rounded-full" />
        </div>
      </AppLayout>
    )
  }

  // 无规划 → 简洁提示，引导去私人助理
  if (!hasPlan) {
    return (
      <AppLayout>
        <div className="p-6">
          <div className="max-w-xl mx-auto text-center py-20">
            <Kanban className="h-12 w-12 text-muted-foreground mx-auto mb-4" />
            <h2 className="text-xl font-semibold mb-2">还没有规划</h2>
            <p className="text-sm text-muted-foreground mb-6">
              去「私人助理」和 AI 聊聊，一起制定你的第一个规划吧
            </p>
            <a
              href="/chat"
              className="inline-flex items-center gap-2 px-4 py-2 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 transition-colors"
            >
              前往私人助理
            </a>
          </div>
        </div>
      </AppLayout>
    )
  }

  // 有规划 → 规划看板
  return (
    <AppLayout>
      <div className="p-6">
        <div className="mb-6">
          <div className="flex items-center justify-between">
            <div>
              <div className="flex items-center gap-2 mb-1">
                <Kanban className="h-5 w-5" />
                <h1 className="text-xl font-semibold">我的规划</h1>
              </div>
              <p className="text-sm text-muted-foreground">{planGoal || "暂无目标"}</p>
            </div>
            <div className="flex items-center gap-2">
              <button onClick={() => setShowHistory(!showHistory)} className="flex items-center gap-2 px-3 py-2 rounded-md border border-border hover:bg-muted transition-colors text-sm">
                <History className="h-4 w-4" />
                <span>历史版本</span>
              </button>
              <button onClick={() => setEditMode(!editMode)} className="flex items-center gap-2 px-4 py-2 rounded-md border border-border hover:bg-muted transition-colors">
                {editMode ? <X className="h-4 w-4" /> : <Plus className="h-4 w-4" />}
                <span>{editMode ? "退出编辑" : "编辑规划"}</span>
              </button>
            </div>
          </div>
        </div>

        {/* 历史版本切换 */}
        {showHistory && versionHistory.length > 0 && (
          <div className="mb-6 p-4 rounded-lg border border-border bg-card">
            <h3 className="text-sm font-medium mb-3">历史版本</h3>
            <div className="space-y-2">
              {versionHistory.map((v, i) => (
                <div key={i} className={`flex items-center justify-between p-3 rounded-md cursor-pointer transition-colors ${i === versionHistory.length - 1 ? "bg-primary/5 border border-primary/20" : "hover:bg-muted"}`}>
                  <div className="flex items-center gap-3">
                    <RotateCcw className="h-4 w-4 text-muted-foreground" />
                    <div>
                      <p className="text-sm font-medium">{v.version}</p>
                      <p className="text-xs text-muted-foreground">{v.updated_at?.substring(0, 10)}</p>
                    </div>
                  </div>
                  <span className="text-xs text-muted-foreground">{v.description}</span>
                </div>
              ))}
            </div>
          </div>
        )}

        {/* 版本号提示 */}
        <div className="mb-4 text-xs text-muted-foreground">
          版本: {planVersion} {planUpdatedAt ? `· 最后更新 ${planUpdatedAt.substring(0, 10)}` : ""}
        </div>

        {/* 编辑模式工具栏 */}
        {editMode && (
          <div className="mb-4 p-3 rounded-lg border border-primary/20 bg-primary/5 space-y-3">
            <div className="flex items-center justify-between">
              <span className="text-sm font-medium text-primary">✏️ 编辑模式</span>
              <div className="flex items-center gap-2">
                <button onClick={() => { setShowNewStage(true); setShowNewTaskFor(null) }} className="flex items-center gap-1 px-3 py-1 rounded-md bg-primary/10 text-primary text-xs hover:bg-primary/20 transition-colors">
                  <Plus className="h-3 w-3" />新增阶段
                </button>
                <button onClick={() => { setEditMode(false); setShowNewStage(false); setShowNewTaskFor(null) }} className="px-3 py-1 rounded-md bg-primary text-primary-foreground text-xs hover:bg-primary/90 transition-colors">
                  完成编辑
                </button>
              </div>
            </div>
            {/* 新增阶段表单 */}
            {showNewStage && (
              <div className="p-3 rounded-md border border-border bg-background space-y-2">
                <p className="text-xs font-medium">新增阶段</p>
                <input type="text" value={newStageName} onChange={(e) => setNewStageName(e.target.value)}
                  placeholder="阶段名称" className="w-full px-2 py-1.5 text-sm rounded border border-border bg-background focus:outline-none focus:ring-1 focus:ring-primary" />
                <div className="flex gap-2">
                  <input type="date" value={newStageStart} onChange={(e) => setNewStageStart(e.target.value)}
                    className="flex-1 px-2 py-1.5 text-xs rounded border border-border bg-background focus:outline-none" />
                  <span className="text-xs self-center">~</span>
                  <input type="date" value={newStageEnd} onChange={(e) => setNewStageEnd(e.target.value)}
                    className="flex-1 px-2 py-1.5 text-xs rounded border border-border bg-background focus:outline-none" />
                </div>
                <div className="flex justify-end gap-2">
                  <button onClick={() => { setShowNewStage(false); setNewStageName(""); setNewStageStart(""); setNewStageEnd("") }}
                    className="px-2 py-1 text-xs text-muted-foreground hover:text-foreground transition-colors">取消</button>
                  <button onClick={handleAddStage} disabled={!newStageName.trim()}
                    className="px-3 py-1 rounded bg-primary text-primary-foreground text-xs hover:bg-primary/90 disabled:opacity-50 transition-colors">添加</button>
                </div>
              </div>
            )}
          </div>
        )}

        {/* 阶段列表 */}
        <div className="space-y-6">
          {stages.map((stage, stageIndex) => (
            <div key={stageIndex} className="p-5 rounded-lg border border-border bg-card">
              <div className="flex items-start justify-between mb-4">
                <div className="flex-1 min-w-0">
                  {editMode ? (
                    <div className="space-y-1">
                      <div className="flex items-center gap-2">
                        <input type="text" value={stage.name}
                          onChange={(e) => { const ns = [...stages]; ns[stageIndex] = { ...ns[stageIndex], name: e.target.value }; setStages(ns) }}
                          onBlur={() => handleSavePhaseEdit(stage.phaseId, stage.name, stage.startDate, stage.endDate, stage.status)}
                          className="font-semibold text-sm flex-1 px-2 py-1 rounded border border-primary/30 bg-background focus:outline-none focus:ring-1 focus:ring-primary" />
                        {/* 状态下拉 */}
                        <select value={stage.status}
                          onChange={(e) => {
                            const ns = [...stages]; ns[stageIndex] = { ...ns[stageIndex], status: e.target.value as any }; setStages(ns)
                            handleSavePhaseEdit(stage.phaseId, stage.name, stage.startDate, stage.endDate, e.target.value)
                          }}
                          className="text-xs px-1.5 py-1 rounded border border-border bg-background focus:outline-none">
                          <option value="active">进行中</option>
                          <option value="pending">待开始</option>
                          <option value="completed">已完成</option>
                        </select>
                      </div>
                      <div className="flex gap-2">
                        <input type="date" value={stage.startDate || ""}
                          onChange={(e) => { const ns = [...stages]; ns[stageIndex] = { ...ns[stageIndex], startDate: e.target.value }; setStages(ns) }}
                          onBlur={() => handleSavePhaseEdit(stage.phaseId, stage.name, stage.startDate, stage.endDate, stage.status)}
                          className="text-xs flex-1 px-1.5 py-0.5 rounded border border-border bg-background focus:outline-none" />
                        <span className="text-xs text-muted-foreground self-center">~</span>
                        <input type="date" value={stage.endDate || ""}
                          onChange={(e) => { const ns = [...stages]; ns[stageIndex] = { ...ns[stageIndex], endDate: e.target.value }; setStages(ns) }}
                          onBlur={() => handleSavePhaseEdit(stage.phaseId, stage.name, stage.startDate, stage.endDate, stage.status)}
                          className="text-xs flex-1 px-1.5 py-0.5 rounded border border-border bg-background focus:outline-none" />
                        <span className="text-xs text-muted-foreground">每日</span>
                        <input type="number" min="0" max="24" step="1"
                          value={stage.dailyHours ?? ""}
                          onChange={(e) => { const ns = [...stages]; ns[stageIndex] = { ...ns[stageIndex], dailyHours: e.target.value ? Number(e.target.value) : undefined }; setStages(ns) }}
                          onBlur={(e) => handleSavePhaseEdit(stage.phaseId, stage.name, stage.startDate, stage.endDate, stage.status, e.target.value ? Number(e.target.value) : undefined)}
                          placeholder="h"
                          className="w-14 text-xs px-1.5 py-0.5 rounded border border-border bg-background focus:outline-none" />
                        <span className="text-xs text-muted-foreground">h</span>
                      </div>
                    </div>
                  ) : (
                    <>
                      <h2 className="font-semibold mb-1">
                        {stage.name}
                        {newItemIds.has(stage.phaseId) && (
                          <span className="ml-2 inline-flex items-center px-1.5 py-0.5 rounded-full text-[10px] font-medium bg-blue-500/10 text-blue-600 animate-pulse">NEW</span>
                        )}
                      </h2>
                      <p className="text-xs text-muted-foreground">
                        {stage.startDate && stage.endDate ? `${formatDate(stage.startDate)} - ${formatDate(stage.endDate)}` : ""}
                        {stage.dailyHours ? ` · ${stage.dailyHours}h/天` : ""}
                      </p>
                    </>
                  )}
                </div>
                <div className="flex items-center gap-2 flex-shrink-0 ml-2">
                  {!editMode && getStatusBadge(stage.status)}
                  <span className="text-sm text-muted-foreground whitespace-nowrap">
                    {stage.goals.filter((g) => g.completed).length}/{stage.goals.length} 目标
                  </span>
                  {editMode && (
                    <button onClick={() => handleDeleteStage(stage.phaseId)}
                      className="p-1 rounded text-muted-foreground hover:text-red-500 hover:bg-red-500/10 transition-colors" title="删除阶段">
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  )}
                </div>
              </div>

              {/* 进度条 */}
              <div className="h-2 rounded-full bg-muted overflow-hidden mb-3">
                <div
                  className={`h-full transition-all ${
                    stage.status === "completed" ? "bg-green-500" :
                    stage.status === "active" ? "bg-primary" : "bg-muted-foreground/30"
                  }`}
                  style={{ width: `${Math.min(stage.progress * 100, 100)}%` }}
                />
              </div>
              <p className="text-xs text-muted-foreground mb-3">
                进度 {Math.round(stage.progress * 100)}%
              </p>

              {/* v2.2: 阶段目标（goals） */}
              {stage.goals.length > 0 && (
                <div className="mb-4">
                  <h3 className="text-xs font-semibold text-muted-foreground uppercase tracking-wider mb-2 flex items-center gap-1">
                    <Target className="h-3.5 w-3.5" /> 阶段目标
                  </h3>
                  <div className="space-y-1.5">
                    {stage.goals.map((goal, gi) => (
                      <div key={gi} className="flex items-center gap-2 px-2 py-1.5 rounded-md bg-muted/30">
                        <span className="text-xs text-primary">🎯</span>
                        <span className="text-sm">{goal.title}</span>
                        {newItemIds.has(goal.taskId) && (
                          <span className="ml-1 inline-flex items-center px-1.5 py-0.5 rounded-full text-[10px] font-medium bg-blue-500/10 text-blue-600 animate-pulse">NEW</span>
                        )}
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* v2.2: 重要节点（milestones） */}
              {stage.milestones.length > 0 && (
                <div className="mb-4">
                  <h3 className="text-xs font-semibold text-muted-foreground uppercase tracking-wider mb-2 flex items-center gap-1">
                    <Calendar className="h-3.5 w-3.5" /> 重要节点
                  </h3>
                  <div className="space-y-1.5">
                    {stage.milestones.map((ms, mi) => (
                      <div key={mi} className="flex items-center justify-between px-2 py-1.5 rounded-md bg-red-500/5 border border-red-500/10">
                        <div className="flex items-center gap-2">
                          <span className="text-xs">📌</span>
                          <span className="text-sm">{ms.title}</span>
                          {newItemIds.has(ms.taskId) && (
                            <span className="ml-1 inline-flex items-center px-1.5 py-0.5 rounded-full text-[10px] font-medium bg-blue-500/10 text-blue-600 animate-pulse">NEW</span>
                          )}
                        </div>
                        <span className="text-xs text-muted-foreground">{ms.milestoneDate ? ms.milestoneDate.substring(0, 10) : ""}</span>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* 其他任务（daily_recurring 不展示，只保留在编辑模式下可见） */}
              {editMode && stage.tasks.length > 0 && (
                <div className="mb-2">
                  <h3 className="text-xs font-semibold text-muted-foreground uppercase tracking-wider mb-2">每日任务（编辑）</h3>
                  <div className="space-y-1.5">
                    {stage.tasks.map((task, taskIndex) => (
                      <div key={taskIndex} className="flex items-center gap-2 p-2 rounded-md border border-border hover:bg-muted/50 transition-colors">
                        <input type="text" value={task.title}
                          onChange={(e) => {
                            const ns = [...stages]; const nt = [...ns[stageIndex].tasks]
                            nt[taskIndex] = { ...nt[taskIndex], title: e.target.value }
                            ns[stageIndex] = { ...ns[stageIndex], tasks: nt }; setStages(ns)
                            try { planningApi.updateTask({ taskId: task.taskId, title: e.target.value }) } catch { /* ignore */ }
                          }}
                          className="flex-1 text-sm px-2 py-1 rounded border border-primary/30 bg-background focus:outline-none focus:ring-1 focus:ring-primary" />
                        <input type="number" min={0} step={5} value={task.estimatedMinutes || ""}
                          onChange={(e) => {
                            const ns = [...stages]; const nt = [...ns[stageIndex].tasks]
                            nt[taskIndex] = { ...nt[taskIndex], estimatedMinutes: parseInt(e.target.value) || 0 }
                            ns[stageIndex] = { ...ns[stageIndex], tasks: nt }; setStages(ns)
                          }}
                          onBlur={(e) => planningApi.updateTask({ taskId: task.taskId, estimatedMinutes: parseInt(e.target.value) || 0 }).catch(() => {})}
                          placeholder="分钟" className="w-16 text-xs px-1.5 py-1 rounded border border-border bg-background text-center" />
                        <button onClick={() => handleDeleteTask(task.taskId)}
                          className="p-1 rounded text-muted-foreground hover:text-red-500 hover:bg-red-500/10 transition-colors" title="删除任务">
                          <X className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    ))}
                  </div>
                </div>
              )}
              {editMode && (
                <div className="flex gap-2 mt-2">
                  {showNewTaskFor === stageIndex ? (
                    <div className="flex flex-col gap-2 p-2 rounded-md border border-dashed border-border bg-muted/30 w-full">
                      <div className="flex items-center gap-2">
                        <input type="text" value={newTaskTitle} onChange={(e) => setNewTaskTitle(e.target.value)}
                          placeholder="输入任务名称" autoFocus
                          className="flex-1 px-2 py-1 text-sm rounded border border-border bg-background focus:outline-none focus:ring-1 focus:ring-primary" />
                        <button onClick={() => handleAddTask(stageIndex)} disabled={!newTaskTitle.trim()}
                          className="px-2.5 py-1 rounded bg-primary text-primary-foreground text-xs hover:bg-primary/90 disabled:opacity-50 transition-colors">添加</button>
                        <button onClick={() => { setShowNewTaskFor(null); setNewTaskTitle(""); setNewTaskCategory("daily_recurring") }}
                          className="p-1 rounded text-muted-foreground hover:text-foreground transition-colors">
                          <X className="h-3.5 w-3.5" />
                        </button>
                      </div>
                      {/* Fix 9f: 分类选择器 */}
                      <div className="flex gap-1.5">
                        {([
                          { value: "phase_goal", label: "🎯 阶段目标" },
                          { value: "daily_recurring", label: "📋 每日任务" },
                          { value: "milestone", label: "📅 重要节点" },
                        ] as const).map((opt) => (
                          <button
                            key={opt.value}
                            onClick={() => setNewTaskCategory(opt.value)}
                            className={`px-2 py-0.5 rounded text-[10px] border transition-colors ${
                              newTaskCategory === opt.value
                                ? "bg-primary text-primary-foreground border-primary"
                                : "border-border text-muted-foreground hover:bg-muted"
                            }`}
                          >
                            {opt.label}
                          </button>
                        ))}
                      </div>
                    </div>
                  ) : (
                    <button onClick={() => { setShowNewTaskFor(stageIndex); setShowNewStage(false) }}
                      className="flex items-center gap-1 px-3 py-1.5 text-xs text-muted-foreground hover:text-foreground hover:bg-muted rounded-md transition-colors w-full border border-dashed border-border">
                      <Plus className="h-3 w-3" />新增任务
                    </button>
                  )}
                </div>
              )}
            </div>
          ))}
        </div>
      </div>
    </AppLayout>
  )
}