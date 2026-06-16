<template>
  <AppLayout>
    <div class="p-6 max-w-4xl mx-auto space-y-6">
      <div class="flex items-center justify-between">
        <h1 class="text-xl font-bold">日历</h1>
        <div class="flex items-center gap-2">
          <button @click="prevMonth" class="p-1.5 rounded-md hover:bg-muted">&lt;</button>
          <span class="text-sm font-medium">{{ yearMonth }}</span>
          <button @click="nextMonth" class="p-1.5 rounded-md hover:bg-muted">&gt;</button>
        </div>
      </div>
      <div v-if="loading" class="text-center text-sm text-muted-foreground py-10">加载中...</div>
      <div v-else>
        <!-- 星期头 -->
        <div class="grid grid-cols-7 gap-1 mb-1">
          <div v-for="d in weekDays" :key="d" class="text-center text-[10px] text-muted-foreground py-1">{{ d }}</div>
        </div>
        <!-- 日期格 -->
        <div class="grid grid-cols-7 gap-1">
          <div v-for="(day, i) in calendarDays" :key="i"
            class="min-h-20 p-1.5 rounded-md border transition-colors cursor-pointer relative"
            :class="day.isToday ? 'border-primary bg-primary/5' : day.isCurrentMonth ? 'border-border bg-card hover:bg-muted/50' : 'border-border/50 bg-muted/20 text-muted-foreground'"
            @click="selectDay(day)">
            <span class="text-xs" :class="day.isToday ? 'font-bold text-primary' : ''">{{ day.day }}</span>
            <div class="mt-1 space-y-0.5">
              <div v-for="task in day.tasks" :key="task.id"
                class="text-[9px] px-1 py-0.5 rounded truncate"
                :class="task.completed ? 'line-through opacity-50' : ''"
                :style="{ backgroundColor: task.source === 'milestone' ? 'rgba(239,68,68,0.1)' : task.source === 'weekly' ? 'rgba(139,92,246,0.1)' : 'rgba(59,130,246,0.1)' }">
                {{ task.title }}
              </div>
            </div>
          </div>
        </div>
      </div>
      <!-- 日详情弹窗 -->
      <div v-if="selectedDay" class="fixed inset-0 z-50 bg-black/30 flex items-center justify-center" @click.self="selectedDay = null">
        <div class="bg-card border border-border rounded-xl p-6 w-full max-w-md mx-4 space-y-4">
          <div class="flex justify-between items-center">
            <h3 class="font-medium">{{ selectedDay.dateStr }}</h3>
            <button @click="selectedDay = null" class="p-1 rounded-md hover:bg-muted">
              <svg xmlns="http://www.w3.org/2000/svg" class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18M6 6l12 12"/></svg>
            </button>
          </div>
          <div v-if="selectedDay.tasks.length" class="space-y-1">
            <div v-for="task in selectedDay.tasks" :key="task.id" class="flex items-center gap-2 px-3 py-2 rounded-md bg-muted/50">
              <input type="checkbox" :checked="task.completed" @change="toggleTaskComplete(task)" class="rounded" />
              <span class="flex-1 text-sm">{{ task.title }}</span>
              <span class="text-[10px] text-muted-foreground">{{ task.source }}</span>
            </div>
          </div>
          <p v-else-if="selectedDay.tasks === undefined" class="text-xs text-muted-foreground">加载中...</p>
          <p v-else class="text-xs text-muted-foreground">暂无任务</p>
          <button @click="addTaskToDay" class="w-full py-2 rounded-md border border-dashed border-border text-xs text-muted-foreground hover:bg-muted">+ 添加任务</button>
          <div v-if="showAddTask" class="space-y-2">
            <input v-model="newTaskTitle" placeholder="任务名称"
              class="w-full px-3 py-2 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring" />
            <div class="flex gap-2">
              <button @click="handleCreateTask" class="flex-1 py-1.5 rounded-md bg-primary text-primary-foreground text-xs hover:bg-primary/90">保存</button>
              <button @click="showAddTask = false" class="px-3 py-1.5 rounded-md border border-border text-xs hover:bg-muted">取消</button>
            </div>
          </div>
        </div>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, computed, onMounted } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { calendarApi, todoApi } from "@/api/index.js"
import { getLocalDateStr } from "@/utils/helpers.js"

const loading = ref(true); const yearMonth = ref("")
const phases = ref([]); const milestones = ref([]); const dailyTasks = ref([])
const selectedDay = ref(null); const showAddTask = ref(false); const newTaskTitle = ref("")
const currentDate = ref(new Date())
const weekDays = ["日", "一", "二", "三", "四", "五", "六"]

const calendarDays = computed(() => {
  const year = currentDate.value.getFullYear()
  const month = currentDate.value.getMonth()
  const firstDay = new Date(year, month, 1).getDay()
  const daysInMonth = new Date(year, month + 1, 0).getDate()
  const today = new Date()
  const todayStr = getLocalDateStr(today)
  const result = []
  for (let d = 1; d <= daysInMonth; d++) {
    const date = new Date(year, month, d)
    const dateStr = getLocalDateStr(date)
    result.push({
      day: d, dateStr, isToday: dateStr === todayStr, isCurrentMonth: true,
      tasks: getTasksForDate(dateStr),
    })
  }
  return result
})

function getTasksForDate(dateStr) {
  const tasks = []
  if (dailyTasks.value?.items) {
    for (const item of dailyTasks.value.items) {
      if (item.date === dateStr || item.completion_date === dateStr) {
        tasks.push({ id: item.plan_task_id || item.id, title: item.title, completed: item.completed, source: item.source || "daily" })
      }
    }
  }
  if (milestones.value) {
    for (const m of milestones.value) {
      if (m.date === dateStr) tasks.push({ id: m.title, title: "?? " + m.title, completed: false, source: "milestone" })
    }
  }
  return tasks
}

onMounted(async () => {
  try {
    const res = await calendarApi.getPhases()
    if (res.code === 200 && res.data) {
      phases.value = res.data.phases || []
      milestones.value = res.data.milestones || []
      dailyTasks.value = res.data.daily_tasks || []
    }
  } catch { /* ignore */ }
  finally { loading.value = false }
  updateYearMonth()
})

function updateYearMonth() {
  const y = currentDate.value.getFullYear()
  const m = currentDate.value.getMonth() + 1
  yearMonth.value = y + "年" + m + "月"
}

function prevMonth() { currentDate.value.setMonth(currentDate.value.getMonth() - 1); currentDate.value = new Date(currentDate.value); updateYearMonth() }
function nextMonth() { currentDate.value.setMonth(currentDate.value.getMonth() + 1); currentDate.value = new Date(currentDate.value); updateYearMonth() }

function selectDay(day) {
  selectedDay.value = { ...day, tasks: getTasksForDate(day.dateStr) }
  showAddTask.value = false
}

async function toggleTaskComplete(task) {
  if (task.plan_task_id) {
    try { await calendarApi.toggleCompletion(task.plan_task_id, !task.completed, selectedDay.value?.dateStr) } catch { /* ignore */ }
  }
}

async function addTaskToDay() { showAddTask.value = true }
async function handleCreateTask() {
  if (!newTaskTitle.value || !selectedDay.value) return
  try {
    await todoApi.create({ title: newTaskTitle.value, due_date: selectedDay.value.dateStr })
    newTaskTitle.value = ""; showAddTask.value = false
  } catch { /* ignore */ }
}
</script>
