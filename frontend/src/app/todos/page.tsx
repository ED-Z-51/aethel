"use client"

import { AppLayout } from "@/components/app-layout"
import { CheckSquare, Plus, Circle } from "lucide-react"
import { useState } from "react"

export default function TodosPage() {
  const [todos, setTodos] = useState([
    { id: 1, title: "心理学基础理论复习", completed: true, priority: "high" },
    { id: 2, title: "实验心理学精读", completed: true, priority: "high" },
    { id: 3, title: "统计心理学专项训练", completed: false, priority: "high" },
    { id: 4, title: "测量心理学知识梳理", completed: false, priority: "medium" },
    { id: 5, title: "历年真题第1套", completed: false, priority: "medium" },
  ])

  const toggleTodo = (id: number) => {
    setTodos(todos.map(todo =>
      todo.id === id ? { ...todo, completed: !todo.completed } : todo
    ))
  }

  const priorityColors = {
    high: "text-red-500",
    medium: "text-yellow-500",
    low: "text-green-500",
  }

  return (
    <AppLayout>
      <div className="p-6">
        {/* Header */}
        <div className="mb-6">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2 mb-1">
              <CheckSquare className="h-5 w-5" />
              <h1 className="text-xl font-semibold">待办清单</h1>
            </div>
            <button className="flex items-center gap-2 px-4 py-2 rounded-md border border-border hover:bg-muted transition-colors">
              <Plus className="h-4 w-4" />
              <span>新增任务</span>
            </button>
          </div>
          <p className="text-sm text-muted-foreground mt-1">与规划自动同步</p>
        </div>

        {/* Progress */}
        <div className="mb-6 p-4 rounded-lg border border-border bg-card">
          <div className="flex items-center justify-between mb-2">
            <span className="text-sm font-medium">今日进度</span>
            <span className="text-sm text-muted-foreground">
              {todos.filter(t => t.completed).length}/{todos.length}
            </span>
          </div>
          <div className="h-2 rounded-full bg-muted overflow-hidden">
            <div
              className="h-full bg-primary transition-all"
              style={{
                width: `${(todos.filter(t => t.completed).length / todos.length) * 100}%`,
              }}
            />
          </div>
        </div>

        {/* Todo List */}
        <div className="space-y-2">
          {todos.map((todo) => (
            <div
              key={todo.id}
              className="flex items-center gap-3 p-4 rounded-lg border border-border bg-card hover:bg-muted/50 transition-colors"
            >
              <button
                onClick={() => toggleTodo(todo.id)}
                className={`p-1 rounded ${
                  todo.completed
                    ? "bg-primary text-primary-foreground"
                    : "bg-muted"
                }`}
              >
                {todo.completed ? (
                  <CheckSquare className="h-4 w-4" />
                ) : (
                  <Circle className="h-4 w-4" />
                )}
              </button>
              <div className="flex-1">
                <p
                  className={`text-sm ${
                    todo.completed ? "text-muted-foreground line-through" : ""
                  }`}
                >
                  {todo.title}
                </p>
              </div>
              <div className={`text-xs ${priorityColors[todo.priority]} uppercase`}>
                {todo.priority}
              </div>
            </div>
          ))}
        </div>
      </div>
    </AppLayout>
  )
}