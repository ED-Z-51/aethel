<template>
  <AppLayout>
    <div class="p-6 max-w-3xl mx-auto space-y-6">
      <h1 class="text-xl font-bold">我的规划</h1>
      <div v-if="loading" class="text-center text-sm text-muted-foreground py-10">加载中...</div>
      <div v-else-if="plan" class="space-y-4">
        <div class="p-4 border border-border rounded-lg bg-card">
          <p class="text-sm font-medium">{{ plan.goal || "未设定目标" }}</p>
          <p class="text-xs text-muted-foreground mt-1">{{ plan.duration_weeks || "?" }} 周 · {{ plan.daily_hours || "?" }}h/天</p>
        </div>
        <div v-for="phase in phases" :key="phase.phase_id" class="border border-border rounded-lg bg-card overflow-hidden">
          <div class="p-4">
            <div class="flex items-center justify-between mb-2">
              <div>
                <h3 class="font-medium">{{ phase.name }}</h3>
                <p class="text-xs text-muted-foreground">第{{ phase.week_start }}-{{ phase.week_end }}周 · {{ phase.daily_hours || plan.daily_hours }}h/天</p>
              </div>
              <span class="text-[10px] px-2 py-0.5 rounded-full"
                :class="phase.status === 'active' ? 'bg-green-50 text-green-700' : phase.status === 'completed' ? 'bg-blue-50 text-blue-700' : 'bg-muted text-muted-foreground'">
                {{ phase.status === "active" ? "进行中" : phase.status === "completed" ? "已完成" : "待开始" }}
              </span>
            </div>
            <!-- 进度条 -->
            <div class="h-2 bg-muted rounded-full overflow-hidden mb-3">
              <div class="h-full rounded-full bg-primary transition-all" :style="{ width: phase.progress * 100 + '%' }"></div>
            </div>
            <!-- 阶段目标 -->
            <div v-if="getGoals(phase).length" class="mb-2">
              <p class="text-[10px] font-medium text-muted-foreground mb-1">?? 阶段目标</p>
              <div v-for="g in getGoals(phase)" :key="g.title" class="text-xs px-2 py-1 rounded bg-blue-50/50 mb-0.5">
                {{ g.title }}{{ g.target ? " → " + g.target : "" }}
              </div>
            </div>
            <!-- 每日任务 -->
            <div v-if="getDailyTasks(phase).length" class="mb-2">
              <p class="text-[10px] font-medium text-muted-foreground mb-1">?? 每日任务</p>
              <div v-for="t in getDailyTasks(phase)" :key="t.task_id" class="text-xs px-2 py-1 rounded bg-green-50/50 mb-0.5 flex justify-between">
                <span>{{ t.title }}</span>
                <span v-if="t.estimated_minutes" class="text-muted-foreground">{{ t.estimated_minutes }}min</span>
              </div>
            </div>
            <!-- 重要节点 -->
            <div v-if="getMilestones(phase).length">
              <p class="text-[10px] font-medium text-muted-foreground mb-1">?? 重要节点</p>
              <div v-for="m in getMilestones(phase)" :key="m.task_id" class="text-xs px-2 py-1 rounded bg-red-50/50 mb-0.5">
                ?? {{ m.milestone_date || m.title }} {{ m.title }}
              </div>
            </div>
          </div>
        </div>
        <button @click="editMode = !editMode"
          class="w-full py-2 rounded-md border border-border text-sm text-muted-foreground hover:bg-muted transition-colors">
          {{ editMode ? "完成编辑" : "调整规划" }}
        </button>
      </div>
      <p v-else class="text-center text-sm text-muted-foreground py-10">暂无规划，去 <router-link to="/chat" class="text-primary hover:underline">对话页</router-link> 创建一个吧</p>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, onMounted } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { planningApi } from "@/api/index.js"

const plan = ref(null); const phases = ref([]); const loading = ref(true)
const editMode = ref(false)

onMounted(async () => {
  try {
    const res = await planningApi.getCurrent()
    if (res.code === 200 && res.data) {
      plan.value = res.data
      phases.value = res.data.phases || []
    }
  } catch { /* ignore */ }
  finally { loading.value = false }
})

function getGoals(phase) { return (phase.goals || phase.tasks?.filter?.(t => t.task_category === "phase_goal") || []) }
function getDailyTasks(phase) { return (phase.daily_tasks || phase.tasks?.filter?.(t => t.task_category === "daily_recurring") || []) }
function getMilestones(phase) { return (phase.milestones || phase.tasks?.filter?.(t => t.task_category === "milestone") || []) }
</script>
