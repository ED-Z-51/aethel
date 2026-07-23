<template>
  <AppLayout>
    <div v-if="!isLoggedIn" class="p-6 text-center py-20">
      <svg class="h-12 w-12 mx-auto mb-4 text-muted-foreground" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
      <h2 class="text-lg font-semibold mb-2">请先登录</h2><p class="text-sm text-muted-foreground">登录后即可管理待办事项</p>
    </div>
    <div v-else class="p-6">
      <!-- Header -->
      <div class="flex items-center justify-between mb-6">
        <div>
          <div class="flex items-center gap-2 mb-1">
            <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
            <h1 class="text-xl font-semibold">待办清单</h1>
          </div>
          <p class="text-sm text-muted-foreground">与规划自动同步</p>
        </div>
        <div class="flex items-center gap-2">
          <div class="relative">
            <button @click="showFilter = !showFilter" class="flex items-center gap-1.5 px-3 py-2 rounded-md border border-border hover:bg-muted text-sm">
              <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="22 3 2 3 10 12.46 10 19 14 21 14 12.46 22 3"/></svg>
              <span>{{ filter === "all" ? "全部" : filter === "daily_recurring" ? "每日" : filter === "planning" ? "规划" : "手动" }}</span>
            </button>
            <div v-if="showFilter" class="absolute right-0 top-full mt-1 w-28 p-1 rounded-lg border border-border bg-card shadow-lg z-10">
              <button v-for="f in filters" :key="f.key" @click="filter=f.key;showFilter=false"
                :class="['w-full text-left px-3 py-1.5 rounded-md text-sm transition-colors', filter === f.key ? 'bg-muted font-medium' : 'hover:bg-muted']">{{ f.label }}</button>
            </div>
          </div>
          <button @click="showNew=true;newDueDate=getLocalDateStr()" class="flex items-center gap-2 px-4 py-2 rounded-md bg-primary text-primary-foreground hover:bg-primary/90 text-sm">
            <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>
            <span>新增任务</span>
          </button>
        </div>
      </div>

      <!-- Progress（时间加权） -->
      <div class="mb-6 p-4 rounded-lg border border-border bg-card">
        <div class="flex items-center justify-between mb-2">
          <div class="flex items-center gap-2">
            <span class="text-sm font-medium">总进度</span>
            <span class="text-xs px-1.5 py-0.5 rounded-full" :class="(summary?.total ?? 0) > 0 && (summary?.completion_rate ?? 0) >= 1 ? 'bg-green-500/10 text-green-600' : 'bg-muted text-muted-foreground'">{{ (summary?.total ?? 0) > 0 && (summary?.completion_rate ?? 0) >= 1 ? '全部完成' : '进行中' }}</span>
          </div>
          <span class="text-sm text-muted-foreground">{{ progress }}/{{ total }} 项 · {{ summary?.completed_estimated ?? 0 }}/{{ summary?.total_estimated ?? 0 }} 分钟</span>
        </div>
        <div class="h-2 rounded-full bg-muted overflow-hidden">
          <div class="h-full bg-primary transition-all" :style="{ width: Math.min((summary?.completion_rate ?? 0) * 100, 100) + '%' }"></div>
        </div>
        <div class="flex items-center gap-4 mt-2 text-xs text-muted-foreground">
          <span>每日任务: {{ summary?.from_daily_recurring ?? 0 }} 项</span>
          <span>规划同步: {{ summary?.from_planning ?? 0 }} 项</span>
          <span>手动添加: {{ summary?.from_manual ?? 0 }} 项</span>
        </div>
      </div>

      <!-- New Modal -->
      <div v-if="showNew" class="fixed inset-0 z-50 flex items-center justify-center bg-black/30" @click="showNew=false">
        <div class="bg-card border border-border rounded-xl p-6 w-full max-w-md mx-4 shadow-xl" @click.stop>
          <div class="flex items-center justify-between mb-4"><h3 class="font-semibold">新建任务</h3><button @click="showNew=false" class="p-1 hover:bg-muted rounded"><svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18M6 6l12 12"/></svg></button></div>
          <input v-model="newTitle" @keyup.enter="handleCreate" placeholder="任务名称" autofocus class="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-3" />
          <div class="flex gap-2 mb-3">
            <button v-for="p in ['P0','P1','P2']" :key="p" @click="newPriority=p"
              :class="['px-3 py-1.5 rounded-md text-sm border transition-colors', newPriority === p ? 'bg-primary text-primary-foreground border-primary' : 'border-border hover:bg-muted']">{{ p }}</button>
          </div>
          <select v-model="newStage" class="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-3">
            <option value="">所属阶段（选填）</option>
            <option v-for="s in stageOptions" :key="s" :value="s">{{ s }}</option>
          </select>
          <label class="text-xs text-muted-foreground block mb-1">预计时长（分钟，选填）</label>
          <input v-model="newEstimatedMinutes" placeholder="0" class="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-3" />
          <label class="text-xs text-muted-foreground block mb-1">截止日期</label>
          <input v-model="newDueDate" type="date" class="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-4" />
          <div class="flex gap-2">
            <button @click="handleCreate" class="flex-1 px-4 py-2.5 rounded-lg bg-primary text-primary-foreground hover:bg-primary/90 text-sm font-medium">创建</button>
            <button @click="showNew=false" class="px-4 py-2.5 rounded-lg border border-border hover:bg-muted text-sm">取消</button>
          </div>
        </div>
      </div>

      <!-- Todo List -->
      <div class="space-y-2">
        <div v-if="loading" class="text-center py-12"><svg class="h-6 w-6 mx-auto animate-spin text-muted-foreground" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg></div>
        <div v-else-if="filteredTodos.length === 0" class="text-center py-12 text-muted-foreground">
          <svg class="h-8 w-8 mx-auto mb-2 opacity-50" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
          <p class="text-sm">暂无待办任务</p>
          <button @click="showNew=true" class="mt-3 text-sm text-primary hover:underline">+ 新建一个</button>
        </div>
        <div v-for="todo in filteredTodos" :key="todo.todo_id"
          class="flex items-center gap-3 p-4 rounded-lg border border-border bg-card hover:bg-muted/50 transition-colors group">
          <button @click="handleToggle(todo)"
            :class="['p-1 rounded flex-shrink-0 transition-colors', todo.status === 'completed' ? 'bg-primary text-primary-foreground' : isPlanningTodo(todo) ? 'bg-blue-500/20 hover:bg-blue-500/30' : 'bg-muted hover:bg-primary/20']">
            <svg v-if="todo.status === 'completed'" class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
            <svg v-else class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/></svg>
          </button>
          <div class="flex-1 min-w-0">
            <p class="text-sm" :class="todo.status === 'completed' ? 'text-muted-foreground line-through' : ''">{{ todo.title }}</p>
            <div class="flex items-center gap-2 mt-1">
              <span v-if="todo.estimated_minutes" class="text-[10px] text-muted-foreground/60">{{ todo.estimated_minutes }}min</span>
              <span class="text-[10px] px-1.5 py-0.5 rounded-full"
                :class="todo.priority === 'P0' ? 'text-red-500 bg-red-500/10' : todo.priority === 'P1' ? 'text-yellow-500 bg-yellow-500/10' : 'text-green-500 bg-green-500/10'">{{ todo.priority }}</span>
              <span v-if="todo.stage" class="text-[10px] text-muted-foreground flex items-center gap-1">
                <svg class="h-2.5 w-2.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 22h16a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2H8a2 2 0 0 0-2 2v16a2 2 0 0 1-2 2Zm0 0a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2h2"/></svg>
                {{ todo.stage }}
              </span>
              <span :class="['text-[10px]', isPlanningTodo(todo) ? 'text-blue-500' : 'text-muted-foreground']">
                {{ todo.source === "weekly" ? "周任务" : todo.source === "daily_recurring" ? repeatLabel(todo) : "手动" }}
              </span>
            </div>
            <div v-if="todo.estimated_minutes" class="flex items-center gap-2 mt-1">
              <div class="flex-1 h-1.5 rounded-full bg-muted overflow-hidden">
                <div class="h-full rounded-full bg-primary transition-all" :style="{ width: Math.min(100, ((pomodoroMinutes[todoProgressKey(todo)] || 0) / todo.estimated_minutes) * 100) + '%' }"></div>
              </div>
              <span class="text-[10px] text-muted-foreground/60 flex-shrink-0">
                <svg class="h-2.5 w-2.5 inline mr-0.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                {{ pomodoroMinutes[todoProgressKey(todo)] || 0 }}/{{ todo.estimated_minutes }}min
              </span>
            </div>
          </div>
          <button @click="openEdit(todo)" class="p-1.5 rounded-md opacity-0 group-hover:opacity-100 hover:bg-muted text-muted-foreground transition-all" title="编辑">
            <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
          </button>
          <button @click="deleteClick(todo)" class="p-1.5 rounded-md opacity-0 group-hover:opacity-100 hover:bg-red-500/10 text-red-500 transition-all" :title="isPlanningTodo(todo) ? '忽略当天' : '删除'">
            <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18M6 6l12 12"/></svg>
          </button>
        </div>
      </div>

      <!-- Edit Modal -->
      <div v-if="editingTodo" class="fixed inset-0 z-50 flex items-center justify-center bg-black/30" @click="editingTodo=null">
        <div class="bg-card border border-border rounded-xl p-6 w-full max-w-md mx-4 shadow-xl" @click.stop>
          <div class="flex items-center justify-between mb-4">
            <h3 class="font-semibold">编辑任务</h3>
            <button @click="editingTodo=null" class="p-1 hover:bg-muted rounded"><svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18M6 6l12 12"/></svg></button>
          </div>
          <label class="text-xs text-muted-foreground block mb-1">任务名称</label>
          <input v-model="editTitle" @keyup.enter="handleUpdate" autofocus class="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-3" />
          <label class="text-xs text-muted-foreground block mb-1">预计时长（分钟）</label>
          <input v-model="editEstimatedMinutes" type="number" min="0" step="5" class="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-3" />
          <template v-if="editingTodo.source === 'manual'">
            <label class="text-xs text-muted-foreground block mb-1">截止日期</label>
            <input v-model="editDueDate" type="date" class="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-4" />
          </template>
          <template v-else>
            <p class="text-xs text-muted-foreground mb-3">规划同步任务会更新该规划任务本身，后续日期也会使用新的名称和预计时长。</p>
            <!-- v2.4: 重复周期 -->
            <div class="border-t border-border pt-3 mb-3">
              <div class="flex flex-wrap gap-1.5 mb-2">
                <span class="text-[10px] text-muted-foreground self-center mr-1">🔄 重复：</span>
                <button v-for="opt in repeatOptions" :key="opt.value" @click="editRepeatType=opt.value"
                  :class="['px-2 py-0.5 rounded text-[10px] border transition-colors', editRepeatType===opt.value ? 'bg-primary/80 text-primary-foreground border-primary' : 'border-border text-muted-foreground hover:bg-muted']">{{ opt.label }}</button>
              </div>
              <div v-if="editRepeatType==='interval'" class="flex items-center gap-2 text-xs">
                <span class="text-muted-foreground">每</span>
                <input v-model="editRepeatIntervalDays" type="number" min="1" max="365" class="w-14 text-xs px-1.5 py-0.5 rounded border border-border bg-background text-center" />
                <span class="text-muted-foreground">天</span>
              </div>
              <div v-if="editRepeatType==='monthly'" class="flex items-center gap-2 text-xs">
                <span class="text-muted-foreground">每月</span>
                <input v-model="editRepeatMonthDay" type="number" min="1" max="31" class="w-14 text-xs px-1.5 py-0.5 rounded border border-border bg-background text-center" />
                <span class="text-muted-foreground">号</span>
              </div>
            </div>
          </template>
          <div class="flex justify-end gap-2">
            <button @click="editingTodo=null" class="px-4 py-2.5 rounded-lg border border-border hover:bg-muted text-sm">取消</button>
            <button @click="handleUpdate" :disabled="!editTitle.trim()" class="px-4 py-2.5 rounded-lg bg-primary text-primary-foreground hover:bg-primary/90 text-sm font-medium disabled:opacity-40">保存</button>
          </div>
        </div>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, computed, onMounted, watch } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { useAuthStore } from "@/store/index.js"
import { todoApi, timerApi, planningApi, calendarApi } from "@/api/index.js"
import { getLocalDateStr } from "@/utils/helpers.js"

const auth = useAuthStore()
const isLoggedIn = computed(() => auth.isLoggedIn)
const todos = ref([]); const summary = ref(null)
const filter = ref("all"); const showFilter = ref(false); const loading = ref(true)
const pomodoroMinutes = ref({})
const showNew = ref(false); const newTitle = ref(""); const newPriority = ref("P1")
const newStage = ref(""); const newDueDate = ref(getLocalDateStr())
const newEstimatedMinutes = ref("")
const editingTodo = ref(null); const editTitle = ref(""); const editDueDate = ref(""); const editEstimatedMinutes = ref("")
const stageOptions = ref([])
// v2.4: 重复周期编辑
const editRepeatType = ref("daily")
const editRepeatIntervalDays = ref(3)
const editRepeatMonthDay = ref(1)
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
const filters = [{key:"all",label:"全部"},{key:"daily_recurring",label:"每日任务"},{key:"planning",label:"规划同步"},{key:"manual",label:"手动添加"}]
const priorityColors = { P0: "text-red-500 bg-red-500/10", P1: "text-yellow-500 bg-yellow-500/10", P2: "text-green-500 bg-green-500/10" }
// v2.4: 重复周期标签
const repeatLabels = {
  daily: "每天", weekday: "工作日", weekend: "周末",
  odd_day: "单日", even_day: "双日",
  interval: "间隔", monthly: "每月", weekly: "每周N", custom: "自定义",
}
function repeatLabel(task) {
  const type = task.repeat_type || task.repeatType || ""
  if (!type) return task.source === "weekly" ? "周任务" : "每日"
  if (type === "daily") return "每天"
  const label = repeatLabels[type] || type
  if (type === "interval" && (task.repeat_config || task.repeatConfig)) {
    try { const cfg = JSON.parse(task.repeat_config || task.repeatConfig); if (cfg.interval_days) return `每${cfg.interval_days}天` } catch {}
  }
  if (type === "monthly" && (task.repeat_config || task.repeatConfig)) {
    try { const cfg = JSON.parse(task.repeat_config || task.repeatConfig); if (cfg.month_day) return `每月${cfg.month_day}号` } catch {}
  }
  return label
}

const filteredTodos = computed(() => {
  if (filter.value === "all") return todos.value
  if (filter.value === "planning") return todos.value.filter(isPlanningTodo)
  return todos.value.filter(t => t.source === filter.value)
})
const progress = computed(() => todos.value.filter(t => t.status === "completed").length)
const total = computed(() => todos.value.length)

async function fetchTodos() {
  loading.value = true
  const res = await todoApi.list({ source: filter.value === "all" ? "all" : filter.value, date: getLocalDateStr() })
  if (res.code === 200 && res.data) { todos.value = res.data.todos; summary.value = res.data.summary }
  loading.value = false
}
async function fetchStages() {
  try {
    const res = await planningApi.getCurrent()
    if (res.code === 200 && res.data) {
      const stages = (res.data.phases || []).map(p => p.name || "")
      stages.push("其他"); stageOptions.value = stages
    }
  } catch {}
}
async function fetchPomodoro() {
  try {
    const res = await timerApi.getToday()
    if (res.code === 200 && res.data) {
      const m = {}
      for (const s of res.data.sessions || []) {
        if (s.task_id) m[s.task_id] = (m[s.task_id] || 0) + Math.round((s.duration_seconds || 0)/60)
      }
      pomodoroMinutes.value = m
    }
  } catch {}
}

async function handleToggle(todo) {
  if (isPlanningTodo(todo) && todo.plan_task_id) {
    await calendarApi.toggleCompletion(todo.plan_task_id, todo.status !== "completed", todo.due_date || undefined)
    fetchTodos(); return
  }
  const res = await todoApi.complete(todo.todo_id)
  if (res.code === 200) fetchTodos()
}

async function handleCreate() {
  if (!newTitle.value.trim()) return
  const estMin = String(parseInt(newEstimatedMinutes.value) || 0)
  const res = await todoApi.create({ title: newTitle.value.trim(), priority: newPriority.value, stage: newStage.value || undefined, source: "manual", due_date: newDueDate.value, estimated_minutes: estMin === "0" ? undefined : estMin })
  if (res.code === 200) { newTitle.value=""; newPriority.value="P1"; newStage.value=""; newDueDate.value=getLocalDateStr(); newEstimatedMinutes.value=""; showNew.value=false; fetchTodos() }
}

function openEdit(todo) {
  editingTodo.value = todo
  editTitle.value = todo.title || ""
  editDueDate.value = todo.due_date || getLocalDateStr()
  editEstimatedMinutes.value = todo.estimated_minutes != null ? String(todo.estimated_minutes) : ""
  // v2.4: 初始化重复周期编辑值
  const rt = todo.repeat_type || todo.repeatType || "daily"
  editRepeatType.value = rt
  if (rt === 'interval' && (todo.repeat_config || todo.repeatConfig)) {
    try { const cfg = JSON.parse(todo.repeat_config || todo.repeatConfig); editRepeatIntervalDays.value = cfg.interval_days || 3 } catch {}
  } else if (rt === 'monthly' && (todo.repeat_config || todo.repeatConfig)) {
    try { const cfg = JSON.parse(todo.repeat_config || todo.repeatConfig); editRepeatMonthDay.value = cfg.month_day || 1 } catch {}
  }
}

async function handleUpdate() {
  if (!editingTodo.value || !editTitle.value.trim()) return
  const minutes = parseInt(editEstimatedMinutes.value)
  const hasMinutes = Number.isFinite(minutes) && minutes >= 0
  let res
  if (editingTodo.value.source === "manual") {
    res = await todoApi.update(editingTodo.value.todo_id, {
      title: editTitle.value.trim(),
      due_date: editDueDate.value || undefined,
      estimated_minutes: hasMinutes ? String(minutes) : undefined,
    })
  } else if (editingTodo.value.plan_task_id) {
    // v2.4: 编辑时同步重复周期
    const body = {
      taskId: editingTodo.value.plan_task_id,
      title: editTitle.value.trim(),
      estimatedMinutes: hasMinutes ? minutes : undefined,
    }
    const rt = editRepeatType.value
    if (rt !== (editingTodo.value.repeat_type || editingTodo.value.repeatType || 'daily')) {
      body.repeatType = rt
      if (rt === 'interval') {
        body.repeatConfig = JSON.stringify({ interval_days: parseInt(editRepeatIntervalDays.value) || 3 })
      } else if (rt === 'monthly') {
        body.repeatConfig = JSON.stringify({ month_day: parseInt(editRepeatMonthDay.value) || 1 })
      }
    }
    res = await planningApi.updateTask(body)
  }
  if (!res || res.code === 200) {
    editingTodo.value = null
    editTitle.value = ""; editDueDate.value = ""; editEstimatedMinutes.value = ""
    await fetchTodos()
  }
}

function deleteClick(todo) {
  if (isPlanningTodo(todo)) { if (confirm('确定忽略今天的该任务？')) todoApi.delete(todo.todo_id).then(() => fetchTodos()) }
  else { if (confirm('确定删除此任务？')) todoApi.delete(todo.todo_id).then(() => fetchTodos()) }
}

function isPlanningTodo(todo) {
  return todo?.source === "daily_recurring" || todo?.source === "weekly" || todo?.source === "planning"
}

function todoProgressKey(todo) {
  return todo?.plan_task_id || todo?.todo_id || ""
}

onMounted(() => { auth.restoreSession(); fetchTodos(); fetchStages(); fetchPomodoro() })
watch(filter, () => fetchTodos())
</script>
