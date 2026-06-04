"use client"

import { useState } from "react"
import { AppLayout } from "@/components/app-layout"
import { CheckSquare, Plus, Circle, Kanban, ChevronDown, Filter } from "lucide-react"

interface Todo {
  id: number
  title: string
  completed: boolean
  priority: "P0" | "P1" | "P2"
  stage?: string
  source: "planning" | "manual"
}

export default function TodosPage() {
  const [todos, setTodos] = useState<Todo[]>([
    { id: 1, title: "心理学基础理论复习", completed: true, priority: "P0", stage: "第一阶段", source: "planning" },
    { id: 2, title: "实验心理学精读", completed: true, priority: "P0", stage: "第一阶段", source: "planning" },
    { id: 3, title: "统计心理学专项训练", completed: false, priority: "P0", stage: "第一阶段", source: "planning" },
    { id: 4, title: "测量心理学知识梳理", completed: false, priority: "P1", stage: "第一阶段", source: "planning" },
    { id: 5, title: "历年真题第1套", completed: false, priority: "P1", stage: "第二阶段", source: "planning" },
    { id: 6, title: "整理错题本", completed: false, priority: "P2", source: "manual" },
  ])

  const [filter, setFilter] = useState<"all" | "planning" | "manual">("all")
  const [showFilter, setShowFilter] = useState(false)

  const toggleTodo = (id: number) => {
    setTodos(todos.map((todo) => (todo.id === id ? { ...todo, completed: !todo.completed } : todo)))
  }

  const priorityColors: Record<string, string> = {
    P0: "text-red-500 bg-red-500/10",
    P1: "text-yellow-500 bg-yellow-500/10",
    P2: "text-green-500 bg-green-500/10",
  }

  const filteredTodos = filter === "all" ? todos : todos.filter((t) => t.source === filter)
  const progress = todos.filter((t) => t.completed).length
  const total = todos.length

  return (
    <AppLayout>
      <div className="p-6">
        {/* Header */}
        <div className="flex items-center justify-between mb-6">
          <div>
            <div className="flex items-center gap-2 mb-1">
              <CheckSquare className="h-5 w-5" />
              <h1 className="text-xl font-semibold">待办清单</h1>
            </div>
            <p className="text-sm text-muted-foreground">与规划自动同步</p>
          </div>
          <div className="flex items-center gap-2">
            <div className="relative">
              <button
                onClick={() => setShowFilter(!showFilter)}
                className="flex items-center gap-1.5 px-3 py-2 rounded-md border border-border hover:bg-muted transition-colors text-sm"
              >
                <Filter className="h-3.5 w-3.5" />
                <span>{filter === "all" ? "全部" : filter === "planning" ? "规划" : "手动"}</span>
              </button>
              {showFilter && (
                <div className="absolute right-0 top-full mt-1 w-28 p-1 rounded-lg border border-border bg-card shadow-lg z-10">
                  {(["all", "planning", "manual"] as const).map((f) => (
                    <button
                      key={f}
                      onClick={() => { setFilter(f); setShowFilter(false) }}
                      className={"w-full text-left px-3 py-1.5 rounded-md text-sm transition-colors " + (filter === f ? "bg-muted font-medium" : "hover:bg-muted")}
                    >
                      {f === "all" ? "全部" : f === "planning" ? "规划同步" : "手动添加"}
                    </button>
                  ))}
                </div>
              )}
            </div>
            <button className="flex items-center gap-2 px-4 py-2 rounded-md border border-border hover:bg-muted transition-colors">
              <Plus className="h-4 w-4" />
              <span>新增任务</span>
            </button>
          </div>
        </div>

        {/* Progress */}
        <div className="mb-6 p-4 rounded-lg border border-border bg-card">
          <div className="flex items-center justify-between mb-2">
            <div className="flex items-center gap-2">
              <span className="text-sm font-medium">今日进度</span>
              <span className={"text-xs px-1.5 py-0.5 rounded-full " + (progress === total ? "bg-green-500/10 text-green-600" : "bg-muted text-muted-foreground")}>
                {progress === total ? "全部完成" : "进行中"}
              </span>
            </div>
            <span className="text-sm text-muted-foreground">{progress}/{total}</span>
          </div>
          <div className="h-2 rounded-full bg-muted overflow-hidden">
            <div className="h-full bg-primary transition-all" style={{ width: (progress / total) * 100 + "%" }} />
          </div>
          <div className="flex items-center gap-4 mt-2 text-xs text-muted-foreground">
            <span>规划同步: {todos.filter((t) => t.source === "planning").length} 项</span>
            <span>手动添加: {todos.filter((t) => t.source === "manual").length} 项</span>
          </div>
        </div>

        {/* Todo List */}
        <div className="space-y-2">
          {filteredTodos.length === 0 && (
            <div className="text-center py-12 text-muted-foreground">
              <CheckSquare className="h-8 w-8 mx-auto mb-2 opacity-50" />
              <p className="text-sm">暂无待办任务</p>
            </div>
          )}
          {filteredTodos.map((todo) => (
            <div
              key={todo.id}
              className="flex items-center gap-3 p-4 rounded-lg border border-border bg-card hover:bg-muted/50 transition-colors"
            >
              <button
                onClick={() => toggleTodo(todo.id)}
                className={"p-1 rounded flex-shrink-0 " + (todo.completed ? "bg-primary text-primary-foreground" : "bg-muted")}
              >
                {todo.completed ? <CheckSquare className="h-4 w-4" /> : <Circle className="h-4 w-4" />}
              </button>
              <div className="flex-1 min-w-0">
                <p className={"text-sm " + (todo.completed ? "text-muted-foreground line-through" : "")}>{todo.title}</p>
                <div className="flex items-center gap-2 mt-1">
                  <span className={"text-[10px] px-1.5 py-0.5 rounded-full " + priorityColors[todo.priority]}>
                    {todo.priority}
                  </span>
                  {todo.stage && (
                    <span className="text-[10px] text-muted-foreground flex items-center gap-1">
                      <Kanban className="h-2.5 w-2.5" />
                      {todo.stage}
                    </span>
                  )}
                  <span className={"text-[10px] " + (todo.source === "planning" ? "text-primary" : "text-muted-foreground")}>
                    {todo.source === "planning" ? "规划同步" : "手动"}
                  </span>
                </div>
              </div>
            </div>
          ))}
        </div>
      </div>
    </AppLayout>
  )
}