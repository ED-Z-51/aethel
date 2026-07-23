<template>
  <AppLayout>
    <div v-if="loading" class="flex items-center justify-center min-h-[60vh]"><div class="animate-spin h-8 w-8 border-4 border-primary border-t-transparent rounded-full"></div></div>
    <div v-else-if="!hasPlan" class="p-6">
      <div class="max-w-xl mx-auto text-center py-20">
        <svg class="h-12 w-12 text-muted-foreground mx-auto mb-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 5v11"/><path d="M12 5v6"/><path d="M18 5v14"/></svg>
        <h2 class="text-xl font-semibold mb-2">还没有规划</h2>
        <p class="text-sm text-muted-foreground mb-6">去「私人助理」和 AI 聊聊，一起制定你的第一个规划吧</p>
        <router-link to="/chat" class="inline-flex items-center gap-2 px-4 py-2 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90">前往私人助理</router-link>
      </div>
    </div>
    <div v-else class="p-6">
      <div class="mb-6">
        <div class="flex items-center justify-between">
          <div>
            <div class="flex items-center gap-2 mb-1">
              <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 5v11"/><path d="M12 5v6"/><path d="M18 5v14"/></svg>
              <h1 class="text-xl font-semibold">我的规划</h1>
            </div>
            <p class="text-sm text-muted-foreground">{{ planGoal || "暂无目标" }}</p>
          </div>
          <div class="flex items-center gap-2 whitespace-nowrap">
            <button @click="editMode=!editMode" class="flex items-center gap-2 px-4 py-2 rounded-md border border-border hover:bg-muted transition-colors">
              <svg v-if="editMode" class="h-4 w-4 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18M6 6l12 12"/></svg>
              <svg v-else class="h-4 w-4 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>
              <span>{{ editMode ? "完成调整" : "调整规划" }}</span>
            </button>
          </div>
        </div>
      </div>
      <div class="mb-4 text-xs text-muted-foreground">版本: {{ planVersion }}{{ planUpdatedAt ? " · 最后更新 "+planUpdatedAt.substring(0,10) : "" }}</div>
      <!-- edit toolbar -->
      <div v-if="editMode" class="mb-4 p-3 rounded-lg border border-primary/20 bg-primary/5 space-y-3">
        <div class="flex items-center justify-between">
          <span class="text-sm font-medium text-primary">?? 编辑模式</span>
          <div class="flex gap-2">
            <button @click="showNewStage=true;showNewTaskFor=null" class="flex items-center gap-1 px-3 py-1 rounded-md bg-primary/10 text-primary text-xs hover:bg-primary/20">
              <svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>新增阶段
            </button>
            <button @click="editMode=false;showNewStage=false;showNewTaskFor=null" class="px-3 py-1 rounded-md bg-primary text-primary-foreground text-xs">完成编辑</button>
          </div>
        </div>
        <div v-if="showNewStage" class="p-3 rounded-md border border-border bg-background space-y-2">
          <p class="text-xs font-medium">新增阶段</p>
          <input v-model="newStageName" placeholder="阶段名称" class="w-full px-2 py-1.5 text-sm rounded border border-border bg-background focus:outline-none focus:ring-1 focus:ring-primary" />
          <div class="flex gap-2">
            <input v-model="newStageStart" type="date" class="flex-1 px-2 py-1.5 text-xs rounded border border-border bg-background" />
            <span class="text-xs self-center">~</span>
            <input v-model="newStageEnd" type="date" class="flex-1 px-2 py-1.5 text-xs rounded border border-border bg-background" />
          </div>
          <div class="flex justify-end gap-2">
            <button @click="showNewStage=false;newStageName='';newStageStart='';newStageEnd=''" class="px-2 py-1 text-xs text-muted-foreground">取消</button>
            <button @click="handleAddStage" :disabled="!newStageName.trim()" class="px-3 py-1 rounded bg-primary text-primary-foreground text-xs disabled:opacity-50">添加</button>
          </div>
        </div>
      </div>
      <!-- stages -->
      <div class="space-y-6">
        <div v-for="(stage, si) in stages" :key="si" class="p-5 rounded-lg border border-border bg-card">
          <div class="flex items-start justify-between mb-4">
            <div class="flex-1 min-w-0">
              <template v-if="editMode">
                <div class="space-y-1">
                  <div class="flex items-center gap-2">
                    <input v-model="stage.name" @blur="savePhase(stage)" class="font-semibold text-sm flex-1 px-2 py-1 rounded border border-primary/30 bg-background focus:outline-none focus:ring-1 focus:ring-primary" />
                    <select v-model="stage.status" @change="savePhase(stage)" class="text-xs px-1.5 py-1 rounded border border-border bg-background focus:outline-none">
                      <option value="active">进行中</option><option value="pending">待开始</option><option value="completed">已完成</option>
                    </select>
                  </div>
                  <div class="flex gap-2 items-center">
                    <input v-model="stage.startDate" @blur="savePhase(stage)" type="date" class="text-xs flex-1 px-1.5 py-0.5 rounded border border-border bg-background focus:outline-none" />
                    <span class="text-xs text-muted-foreground self-center">~</span>
                    <input v-model="stage.endDate" @blur="savePhase(stage)" type="date" class="text-xs flex-1 px-1.5 py-0.5 rounded border border-border bg-background focus:outline-none" />
                    <span class="text-xs text-muted-foreground">每日</span>
                    <input v-model="stage.dailyHours" @blur="savePhase(stage)" type="number" min="0" max="24" step="1" placeholder="h" class="w-14 text-xs px-1.5 py-0.5 rounded border border-border bg-background focus:outline-none" />
                    <span class="text-xs text-muted-foreground">h</span>
                  </div>
                </div>
              </template>
              <template v-else>
                <h2 class="font-semibold mb-1">{{ stage.name }}<span v-if="newItemIds.has(stage.phaseId)" class="ml-2 inline-flex px-1.5 py-0.5 rounded-full text-[10px] font-medium bg-blue-500/10 text-blue-600 animate-pulse">NEW</span></h2>
                <p class="text-xs text-muted-foreground">{{ stage.startDate && stage.endDate ? formatDate(stage.startDate)+' - '+formatDate(stage.endDate) : '' }}{{ stage.dailyHours ? ' · '+stage.dailyHours+'h/天' : '' }}</p>
              </template>
            </div>
            <div class="flex items-center gap-2 ml-2">
              <div v-if="!editMode">
                <span v-if="stage.status==='completed'" class="flex items-center gap-1 text-xs text-green-600 bg-green-500/10 px-2 py-0.5 rounded-full"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>已完成</span>
                <span v-else-if="stage.status==='active'" class="flex items-center gap-1 text-xs text-blue-600 bg-blue-500/10 px-2 py-0.5 rounded-full"><span class="w-1.5 h-1.5 rounded-full bg-blue-600 animate-pulse"></span>进行中</span>
                <span v-else class="text-xs text-muted-foreground bg-muted px-2 py-0.5 rounded-full">待开始</span>
              </div>
              <span class="text-sm text-muted-foreground">{{ stage.goals.filter(g=>g.completed).length }}/{{ stage.goals.length }} 目标</span>
              <button v-if="editMode" @click="handleDeleteStage(stage.phaseId)" class="p-1 rounded text-muted-foreground hover:text-red-500"><svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 6h18M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg></button>
            </div>
          </div>
          <div class="h-2 rounded-full bg-muted overflow-hidden mb-3">
            <div class="h-full transition-all rounded-full" :class="stage.status==='completed'?'bg-green-500':stage.status==='active'?'bg-primary':'bg-muted-foreground/30'" :style="{width: Math.min(stage.progress*100,100)+'%'}"></div>
          </div>
          <p class="text-xs text-muted-foreground mb-3">进度 {{ Math.round(stage.progress*100) }}%</p>
          <!-- goals -->
          <div v-if="stage.goals.length" class="mb-4">
            <h3 class="text-xs font-semibold text-muted-foreground uppercase tracking-wider mb-2 flex items-center gap-1">
              <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><circle cx="12" cy="12" r="6"/><circle cx="12" cy="12" r="2"/></svg> 阶段目标</h3>
            <div v-for="(g,gi) in stage.goals" :key="gi" class="flex items-center gap-2 px-2 py-1.5 rounded-md bg-muted/30 mb-1">
              <button @click="toggleTaskCompletion('phase_goal', g)" class="flex-shrink-0 p-0.5 rounded transition-colors" :class="g.completed ? 'text-green-600' : 'text-muted-foreground hover:text-green-600'">
                <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path v-if="g.completed" d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline v-if="g.completed" points="22 4 12 14.01 9 11.01"/><circle v-else cx="12" cy="12" r="10"/></svg>
              </button>
              <span class="text-sm" :class="g.completed ? 'text-muted-foreground line-through' : ''">{{ g.title }}</span>
              <span v-if="newItemIds.has(g.taskId)" class="ml-1 inline-flex px-1.5 py-0.5 rounded-full text-[10px] font-medium bg-blue-500/10 text-blue-600 animate-pulse">NEW</span>
            </div>
          </div>
          <!-- milestones -->
          <div v-if="stage.milestones.length" class="mb-4">
            <h3 class="text-xs font-semibold text-muted-foreground uppercase tracking-wider mb-2 flex items-center gap-1">
              <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg> 重要节点</h3>
            <div v-for="(ms,mi) in stage.milestones" :key="mi" class="flex items-center justify-between px-2 py-1.5 rounded-md bg-red-500/5 border border-red-500/10 mb-1">
              <div class="flex items-center gap-2">
                <button @click="toggleTaskCompletion('milestone', ms)" class="flex-shrink-0 p-0.5 rounded transition-colors" :class="ms.completed ? 'text-green-600' : 'text-muted-foreground hover:text-green-600'">
                  <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path v-if="ms.completed" d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline v-if="ms.completed" points="22 4 12 14.01 9 11.01"/><circle v-else cx="12" cy="12" r="10"/></svg>
                </button>
                <span class="text-sm" :class="ms.completed ? 'text-muted-foreground line-through' : ''">{{ ms.title }}</span><span v-if="newItemIds.has(ms.taskId)" class="ml-1 inline-flex px-1.5 py-0.5 rounded-full text-[10px] font-medium bg-blue-500/10 text-blue-600 animate-pulse">NEW</span></div>
              <span class="text-xs text-muted-foreground">{{ ms.milestoneDate ? ms.milestoneDate.substring(0,10) : "" }}</span>
            </div>
          </div>
          <!-- weekly tasks (v2.4: 显示重复周期) -->
          <div v-if="stage.weeklyTasks.length" class="mb-4">
            <h3 class="text-xs font-semibold text-muted-foreground uppercase tracking-wider mb-2 flex items-center gap-1">
              <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg> 周任务</h3>
            <div v-for="(wt,wi) in stage.weeklyTasks" :key="wi" class="flex items-center justify-between px-2 py-1.5 rounded-md bg-purple-500/5 border border-purple-500/10 mb-1">
              <div class="flex items-center gap-2">
                <button @click="toggleTaskCompletion('weekly', wt)" class="flex-shrink-0 p-0.5 rounded transition-colors" :class="wt.completed ? 'text-green-600' : 'text-muted-foreground hover:text-green-600'">
                  <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path v-if="wt.completed" d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline v-if="wt.completed" points="22 4 12 14.01 9 11.01"/><circle v-else cx="12" cy="12" r="10"/></svg>
                </button>
                <span class="text-sm" :class="wt.completed ? 'text-muted-foreground line-through' : ''">{{ wt.title }}</span><span v-if="newItemIds.has(wt.taskId)" class="ml-1 inline-flex px-1.5 py-0.5 rounded-full text-[10px] font-medium bg-blue-500/10 text-blue-600 animate-pulse">NEW</span></div>
              <span class="text-xs text-muted-foreground">🔄 {{ repeatLabel(wt) }}</span>
            </div>
          </div>
          <!-- daily tasks (v2.4: 显示重复周期) -->
          <div v-if="stage.tasks.filter(t=>t.taskCategory==='daily_recurring').length" class="mb-4">
            <h3 class="text-xs font-semibold text-muted-foreground uppercase tracking-wider mb-2 flex items-center gap-1">
              <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg> 每日任务</h3>
            <div v-for="(dt,di) in stage.tasks.filter(t=>t.taskCategory==='daily_recurring')" :key="di" class="flex items-center justify-between px-2 py-1.5 rounded-md bg-green-500/5 border border-green-500/10 mb-1">
              <div class="flex items-center gap-2">
                <span class="text-sm">{{ dt.title }}</span>
                <span v-if="dt.estimatedMinutes" class="text-xs text-muted-foreground">({{ dt.estimatedMinutes }}min)</span>
                <span v-if="dt.repeatType" class="text-[10px] text-purple-500">🔄 {{ repeatLabel(dt) }}</span>
              </div>
            </div>
          </div>
          <!-- edit tasks -->
          <div v-if="editMode && stage.tasks.length" class="mb-2">
            <h3 class="text-xs font-semibold text-muted-foreground uppercase tracking-wider mb-2">每日任务（编辑）</h3>
            <div v-for="(task,ti) in stage.tasks" :key="ti" class="flex items-center gap-2 p-2 rounded-md border border-border hover:bg-muted/50 mb-1">
              <input v-model="task.title" @blur="planningApi.updateTask({taskId:task.taskId,title:task.title})" class="flex-1 text-sm px-2 py-1 rounded border border-primary/30 bg-background" />
              <input :value="task.estimatedMinutes||''" @change="updateTaskMin(task, $event)" type="number" min="0" step="5" placeholder="分钟" class="w-16 text-xs px-1.5 py-1 rounded border border-border bg-background text-center" />
              <button @click="handleDeleteTask(task.taskId)" class="p-1 rounded text-muted-foreground hover:text-red-500"><svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18M6 6l12 12"/></svg></button>
            </div>
          </div>
          <!-- add task -->
          <div v-if="editMode">
            <div v-if="showNewTaskFor===si" class="flex flex-col gap-2 p-2 rounded-md border border-dashed border-border bg-muted/30 w-full">
              <div class="flex items-center gap-2">
                <input v-model="newTaskTitle" placeholder="输入任务名称" autofocus class="flex-1 px-2 py-1 text-sm rounded border border-border bg-background" />
                <button @click="handleAddTask(si)" :disabled="!newTaskTitle.trim()" class="px-2.5 py-1 rounded bg-primary text-primary-foreground text-xs disabled:opacity-50">添加</button>
                <button @click="showNewTaskFor=null;newTaskTitle='';newTaskCategory='daily_recurring';newRepeatType='daily'" class="p-1 rounded text-muted-foreground"><svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18M6 6l12 12"/></svg></button>
              </div>
              <div class="flex gap-1.5">
                <button v-for="opt in catOptions" :key="opt.value" @click="newTaskCategory=opt.value"
                  :class="['px-2 py-0.5 rounded text-[10px] border transition-colors', newTaskCategory===opt.value ? 'bg-primary text-primary-foreground border-primary' : 'border-border text-muted-foreground hover:bg-muted']">{{ opt.label }}</button>
              </div>
              <!-- v2.4: 重复周期选择器 -->
              <div v-if="newTaskCategory==='daily_recurring'||newTaskCategory==='weekly'" class="flex flex-wrap gap-1.5 pt-1 border-t border-border/50">
                <span class="text-[10px] text-muted-foreground self-center mr-1">🔄 重复：</span>
                <button v-for="opt in repeatOptions" :key="opt.value" @click="newRepeatType=opt.value"
                  :class="['px-2 py-0.5 rounded text-[10px] border transition-colors', newRepeatType===opt.value ? 'bg-primary/80 text-primary-foreground border-primary' : 'border-border text-muted-foreground hover:bg-muted']">{{ opt.label }}</button>
              </div>
              <!-- v2.4: 间隔天数/月日配置 -->
              <div v-if="newRepeatType==='interval'" class="flex items-center gap-2 text-xs">
                <span class="text-muted-foreground">每</span>
                <input v-model="newRepeatIntervalDays" type="number" min="1" max="365" class="w-14 text-xs px-1.5 py-0.5 rounded border border-border bg-background text-center" />
                <span class="text-muted-foreground">天</span>
              </div>
              <div v-if="newRepeatType==='monthly'" class="flex items-center gap-2 text-xs">
                <span class="text-muted-foreground">每月</span>
                <input v-model="newRepeatMonthDay" type="number" min="1" max="31" class="w-14 text-xs px-1.5 py-0.5 rounded border border-border bg-background text-center" />
                <span class="text-muted-foreground">号</span>
              </div>
            </div>
            <button v-else @click="showNewTaskFor=si;showNewStage=false;newRepeatType='daily'" class="flex items-center gap-1 px-3 py-1.5 text-xs text-muted-foreground hover:text-foreground hover:bg-muted rounded-md w-full border border-dashed border-border mt-2">
              <svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>新增任务
            </button>
          </div>
        </div>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, onMounted } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { planningApi } from "@/api/index.js"

const hasPlan = ref(false); const planGoal = ref(""); const planVersion = ref("v1.0"); const planUpdatedAt = ref("")
const stages = ref([]); const loading = ref(true); const editMode = ref(false)
const versionHistory = ref([]); const showNewStage = ref(false); const newStageName = ref(""); const newStageStart = ref(""); const newStageEnd = ref("")
const showNewTaskFor = ref(null); const newTaskTitle = ref(""); const newTaskCategory = ref("daily_recurring")
const newItemIds = ref(new Set())
const catOptions = [{value:"phase_goal",label:"🎯 阶段目标"},{value:"daily_recurring",label:"📋 每日任务"},{value:"weekly",label:"📆 周任务"},{value:"milestone",label:"📅 重要节点"}]
// v2.4: 重复周期选项
const newRepeatType = ref("daily")
const newRepeatIntervalDays = ref(3)
const newRepeatMonthDay = ref(1)
const repeatOptions = [
  {value:"daily", label:"每天"},
  {value:"weekday", label:"工作日"},
  {value:"weekend", label:"周末"},
  {value:"odd_day", label:"单日"},
  {value:"even_day", label:"双日"},
  {value:"interval", label:"间隔"},
  {value:"monthly", label:"每月"},
  {value:"weekly", label:"每周N"},
]

function formatDate(d) { if(!d) return ""; const dt = new Date(d); return dt.getFullYear()+"."+String(dt.getMonth()+1).padStart(2,"0")+"."+String(dt.getDate()).padStart(2,"0") }

// v2.4: 重复周期标签
const repeatLabels = {
  daily: "每天", weekday: "工作日", weekend: "周末",
  odd_day: "单日", even_day: "双日",
  interval: "间隔", monthly: "每月", weekly: "每周N",
  custom: "自定义",
}
function repeatLabel(task) {
  const type = task.repeatType || task.repeat_type || ""
  if (!type) return "每周"
  const label = repeatLabels[type] || type
  if (type === "interval" && task.repeatConfig) {
    try {
      const cfg = JSON.parse(task.repeatConfig)
      if (cfg.interval_days) return `每${cfg.interval_days}天`
    } catch {}
  }
  if (type === "monthly" && task.repeatConfig) {
    try {
      const cfg = JSON.parse(task.repeatConfig)
      if (cfg.month_day) return `每月${cfg.month_day}号`
    } catch {}
  }
  if (type === "weekly" && task.weeklySchedule) return "每周" + task.weeklySchedule
  return label
}

async function loadPlan() {
  try {
    const res = await planningApi.getCurrent()
    if (res.code === 200 && res.data) {
      const d = res.data; hasPlan.value = true; planGoal.value = d.goal || ""; planVersion.value = d.version || "v1.0"; planUpdatedAt.value = d.updatedAt || ""
      stages.value = (d.phases || []).map(p => ({
        phaseId: p.phaseId || p.phase_id || "", name: p.name || "", startDate: p.startDate || p.start_date || "", endDate: p.endDate || "",
        progress: p.progress || 0, status: p.status || "pending", dailyHours: p.daily_hours || p.dailyHours || undefined,
        goals: (p.goals || []).map(g => ({ taskId: g.taskId || g.task_id || "", title: g.title || "", completed: g.completed || false })),
        milestones: (p.milestones || []).map(m => ({ taskId: m.taskId || m.task_id || "", title: m.title || "", milestoneDate: m.milestoneDate || m.milestone_date || "", completed: m.completed || false })),
        weeklyTasks: (p.weeklyTasks || p.weekly_tasks || []).map(w => ({ taskId: w.taskId || w.task_id || "", title: w.title || "", completed: w.completed || false, estimatedMinutes: w.estimatedMinutes, weeklySchedule: w.weeklySchedule || w.weekly_schedule || "", repeatType: w.repeatType || w.repeat_type || "", repeatConfig: w.repeatConfig || w.repeat_config || "" })),
        tasks: (p.tasks || []).map(t => ({ taskId: t.taskId || "", title: t.title || "", completed: t.completed || false, estimatedMinutes: t.estimatedMinutes, taskCategory: t.taskCategory || t.task_category || "", repeatType: t.repeatType || t.repeat_type || "", repeatConfig: t.repeatConfig || t.repeat_config || "" })),
      }))
      versionHistory.value = d.versionHistory || [{ version: d.version || "v1.0", updated_at: d.updatedAt || "", description: "当前版本" }]
    }
  } catch { hasPlan.value = false } finally { loading.value = false }
}

async function getPlanId() {
  const res = await planningApi.getCurrent()
  if (res.code === 200 && res.data) return res.data.planId || res.data.id || null
  return null
}

async function handleAddStage() {
  if (!newStageName.value.trim()) return
  const planId = await getPlanId(); if (!planId) return
  const res = await planningApi.createPhase({planId,name:newStageName.value.trim(),weekStart:1,weekEnd:1,startDate:newStageStart.value||undefined,endDate:newStageEnd.value||undefined})
  if (res.data?.phase_id) newItemIds.value = new Set([...newItemIds.value, res.data.phase_id])
  showNewStage.value=false; newStageName.value=""; newStageStart.value=""; newStageEnd.value=""; await loadPlan()
}

async function handleDeleteStage(pid) { if(!confirm("确定删除？")) return; await planningApi.deletePhase(pid); await loadPlan() }

async function handleAddTask(si) {
  if(!newTaskTitle.value.trim()) return
  const stage = stages.value[si]; if(!stage?.phaseId) return
  const planId = await getPlanId(); if(!planId) return
  // v2.4: 构建重复周期配置
  let repeatType = null
  let repeatConfig = null
  if (newTaskCategory.value === 'daily_recurring' || newTaskCategory.value === 'weekly') {
    repeatType = newRepeatType.value
    if (repeatType === 'interval') {
      repeatConfig = JSON.stringify({ interval_days: parseInt(newRepeatIntervalDays.value) || 3 })
    } else if (repeatType === 'monthly') {
      repeatConfig = JSON.stringify({ month_day: parseInt(newRepeatMonthDay.value) || 1 })
    }
  }
  const res = await planningApi.createTask({
    phaseId: stage.phaseId,
    planId,
    title: newTaskTitle.value.trim(),
    taskCategory: newTaskCategory.value,
    repeatType,
    repeatConfig,
  })
  if (res.data?.task_id) newItemIds.value = new Set([...newItemIds.value, res.data.task_id])
  showNewTaskFor.value=null; newTaskTitle.value=""; newTaskCategory.value="daily_recurring"; newRepeatType.value="daily"
  await loadPlan()
}

async function handleDeleteTask(tid) { if(!confirm("确定删除？")) return; await planningApi.deleteTask(tid); await loadPlan() }
async function toggleTaskCompletion(type, item) {
  const newCompleted = !item.completed
  item.completed = newCompleted
  try {
    await planningApi.updateTask({ taskId: item.taskId, completed: newCompleted })
    const stage = stages.value.find(s => s.goals.some(g => g.taskId === item.taskId) || s.milestones.some(m => m.taskId === item.taskId) || s.weeklyTasks.some(w => w.taskId === item.taskId))
    if (stage) {
      const allItems = [...stage.goals, ...stage.milestones, ...stage.weeklyTasks]
      const done = allItems.filter(x => x.completed).length
      stage.progress = allItems.length > 0 ? done / allItems.length : 0
      await planningApi.updatePhase({ phaseId: stage.phaseId, progress: stage.progress })
    }
  } catch {
    item.completed = !newCompleted
  }
}

function savePhase(s) { planningApi.updatePhase({phaseId:s.phaseId,name:s.name,startDate:s.startDate||undefined,endDate:s.endDate||undefined,status:s.status}) }

function updateTaskMin(task, e) { const v = parseInt(e.target.value)||0; task.estimatedMinutes=v; planningApi.updateTask({taskId:task.taskId,estimatedMinutes:v}) }

onMounted(loadPlan)
</script>
