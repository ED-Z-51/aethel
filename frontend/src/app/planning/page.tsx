"use client"

import { AppLayout } from "@/components/app-layout"
import { Kanban, Plus, Check } from "lucide-react"

export default function PlanningPage() {
  const stages = [
    {
      name: "第一阶段：基础巩固",
      date: "2026.06.03 - 2026.07.15",
      tasks: [
        { title: "心理学基础理论复习", completed: true },
        { title: "实验心理学精读", completed: true },
        { title: "统计心理学专项训练", completed: false },
        { title: "测量心理学知识梳理", completed: false },
      ],
    },
    {
      name: "第二阶段：强化提升",
      date: "2026.07.16 - 2026.08.31",
      tasks: [
        { title: "历年真题专项突破", completed: false },
        { title: "热点话题整理", completed: false },
        { title: "答题技巧训练", completed: false },
        { title: "模拟考试", completed: false },
      ],
    },
    {
      name: "第三阶段：冲刺复习",
      date: "2026.09.01 - 2026.09.25",
      tasks: [
        { title: "错题回顾", completed: false },
        { title: "全真模拟", completed: false },
        { title: "考前心理调适", completed: false },
      ],
    },
  ]

  return (
    <AppLayout>
      <div className="p-6">
        {/* Header */}
        <div className="mb-6">
          <div className="flex items-center justify-between">
            <div>
              <div className="flex items-center gap-2 mb-1">
                <Kanban className="h-5 w-5" />
                <h1 className="text-xl font-semibold">智能规划</h1>
              </div>
              <p className="text-sm text-muted-foreground">在职备考心理学，目标 220 分</p>
            </div>
            <button className="flex items-center gap-2 px-4 py-2 rounded-md border border-border hover:bg-muted transition-colors">
              <Plus className="h-4 w-4" />
              <span>调整规划</span>
            </button>
          </div>
        </div>

        {/* Adjustment Alert */}
        <div className="mb-6 p-4 rounded-lg border border-border bg-card">
          <div className="flex items-start gap-3">
            <div className="p-2 rounded-md bg-yellow-500/10 text-yellow-600">
              <Plus className="h-4 w-4" />
            </div>
            <div className="flex-1">
              <h3 className="font-medium mb-1">调整建议</h3>
              <p className="text-sm text-muted-foreground mb-3">
                基于最近 3 天数据，建议在第二阶段增加每日 15 分钟的长难句专项训练时间。
              </p>
              <div className="flex gap-2">
                <button className="px-3 py-1.5 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 transition-colors">
                  采纳建议
                </button>
                <button className="px-3 py-1.5 rounded-md border border-border text-sm hover:bg-muted transition-colors">
                  查看详情
                </button>
              </div>
            </div>
          </div>
        </div>

        {/* Stages */}
        <div className="space-y-6">
          {stages.map((stage, stageIndex) => (
            <div
              key={stageIndex}
              className="p-5 rounded-lg border border-border bg-card"
            >
              <div className="flex items-center justify-between mb-4">
                <div>
                  <h2 className="font-semibold mb-1">{stage.name}</h2>
                  <p className="text-xs text-muted-foreground">{stage.date}</p>
                </div>
                <div className="text-sm text-muted-foreground">
                  {stage.tasks.filter(t => t.completed).length}/{stage.tasks.length} 完成
                </div>
              </div>

              <div className="space-y-2">
                {stage.tasks.map((task, taskIndex) => (
                  <div
                    key={taskIndex}
                    className="flex items-center gap-3 p-3 rounded-md border border-border hover:bg-muted/50 transition-colors"
                  >
                    <div
                      className={`p-1 rounded ${
                        task.completed
                          ? "bg-primary text-primary-foreground"
                          : "bg-muted"
                      }`}
                    >
                      <Check className="h-3 w-3" />
                    </div>
                    <span
                      className={`text-sm ${
                        task.completed ? "text-muted-foreground line-through" : ""
                      }`}
                    >
                      {task.title}
                    </span>
                  </div>
                ))}
              </div>
            </div>
          ))}
        </div>
      </div>
    </AppLayout>
  )
}