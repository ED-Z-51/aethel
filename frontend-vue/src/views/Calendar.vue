<template>
  <AppLayout>
    <div class="p-6 max-w-3xl mx-auto">
      <!-- Header -->
      <div class="flex items-center justify-between mb-6">
        <div>
          <div class="flex items-center gap-2 mb-1">
            <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
            <h1 class="text-xl font-semibold">日历</h1>
          </div>
          <p class="text-sm text-muted-foreground">每日任务直接显示在日历中</p>
        </div>
        <div class="flex items-center gap-2">
          <button @click="viewMode = viewMode === 'default' ? 'phases' : 'default'"
            :class="['flex items-center gap-1.5 px-2.5 py-1 rounded-md text-xs transition-colors', viewMode === 'phases' ? 'bg-gray-100 dark:bg-gray-800 text-gray-700 dark:text-gray-300' : 'border border-border hover:bg-gray-100 dark:hover:bg-gray-800']">
            <svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
            <span>阶段</span>
          </button>
        </div>
      </div>

      <!-- Month Nav -->
      <div class="flex items-center justify-between mb-2">
        <button @click="prevMonth" class="p-1 rounded-md hover:bg-gray-100 dark:hover:bg-gray-800"><svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="m15 18-6-6 6-6"/></svg></button>
        <h2 class="text-sm font-medium">{{ monthLabel }}</h2>
        <button @click="nextMonth" class="p-1 rounded-md hover:bg-gray-100 dark:hover:bg-gray-800"><svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="m9 18 6-6-6-6"/></svg></button>
      </div>

      <!-- Phase Bar -->
      <div v-if="viewMode === 'phases'" class="mb-3">
        <div class="flex h-5 rounded-sm overflow-hidden">
          <div v-for="(p, i) in phases" :key="i"
            class="flex items-center justify-center text-[9px] text-white font-medium"
            :class="['bg-blue-500','bg-green-500','bg-purple-500','bg-orange-500','bg-pink-500'][i % 5]"
            style="flex:1;opacity:0.8">{{ p.name?.slice(0,4) }}</div>
        </div>
      </div>

      <div v-if="loading" class="flex items-center justify-center py-20 text-muted-foreground">
        <svg class="h-6 w-6 animate-spin mr-2" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32" stroke-linecap="round"/></svg>
        <span class="text-sm">加载中...</span>
      </div>
      <div v-else>
        <!-- Weekdays -->
        <div class="grid grid-cols-7 gap-[1px] mb-2">
          <div v-for="d in weekDays" :key="d" class="text-center text-xs text-muted-foreground py-1.5">{{ d }}</div>
        </div>
        <!-- Days -->
        <div class="grid grid-cols-7 gap-[1px]">
          <div v-for="i in firstDayOfWeek" :key="'e'+i" class="min-h-[72px]"></div>
          <div v-for="day in daysInMonth" :key="day" @click="handleDayClick(fmtDate(day))"
            :class="['min-h-[64px] rounded-md flex items-center justify-center text-sm transition-colors cursor-pointer group relative', getDayStyle(fmtDate(day))]">
            <span :class="['inline-flex items-center justify-center w-7 h-7 rounded-full text-xs', getDayNumStyle(fmtDate(day))]">{{ day }}</span>
            <span v-if="highlightedDateSet.has(fmtDate(day))" class="absolute bottom-1.5 w-1 h-1 rounded-full bg-red-400"></span>
            <button @click.stop="openCreateTodo(fmtDate(day))"
              class="absolute bottom-0.5 right-1 opacity-0 group-hover:opacity-100 transition-opacity text-[10px] text-gray-400 hover:text-gray-600 leading-none">+</button>
          </div>
        </div>
      </div>

      <!-- Day Detail -->
      <div v-if="selectedDay" class="mt-4 rounded-lg border border-border bg-card overflow-hidden">
        <div class="flex items-center gap-2 px-4 py-2.5 border-b border-border">
          <div class="w-1.5 h-1.5 rounded-full" :class="dayTodos.length > 0 ? 'bg-green-500' : 'bg-gray-300'"></div>
          <h3 class="font-medium text-sm">{{ selectedDay }}</h3>
          <span v-if="dayTodos.length > 0" class="text-xs text-muted-foreground ml-auto">{{ dayTodos.filter(t => t.completed).length }}/{{ dayTodos.length }} 完成</span>
          <button @click="openCreateTodo(selectedDay)" class="ml-2 text-xs text-primary/70 hover:text-primary">+ 添加</button>
        </div>
        <div v-if="dayTodos.length === 0" class="text-xs text-muted-foreground text-center py-4">当天暂无任务，点击上方「添加」创建</div>
        <div v-else class="space-y-1.5 p-2">
          <div v-for="(todo, ti) in dayTodos" :key="todo.id || ti" class="flex items-center gap-2.5 px-3 py-2 rounded-md hover:bg-muted/50 transition-colors group/item">
            <button @click="toggleCompletion(todo)" :disabled="togglingIds.has(todo.plan_task_id || '')"
              class="p-1 rounded flex-shrink-0 transition-colors cursor-pointer"
              :class="todo.completed ? 'bg-primary text-primary-foreground' : 'hover:bg-muted'">
              <svg v-if="togglingIds.has(todo.plan_task_id || '')" class="h-3.5 w-3.5 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32" stroke-linecap="round"/></svg>
              <svg v-else-if="todo.completed" class="h-3.5 w-3.5 text-green-500" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
              <svg v-else class="h-3.5 w-3.5 text-blue-400" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/></svg>
            </button>
            <span class="text-sm flex-1" :class="todo.completed ? 'text-muted-foreground line-through' : ''">{{ todo.title }}</span>
            <span v-if="todo.estimated_minutes != null" class="text-[10px] text-muted-foreground/60 w-12 text-right">{{ todo.estimated_minutes }}min</span>
            <span v-if="todo.source === 'daily_recurring'" class="text-[10px] text-blue-500 bg-blue-500/10 px-1.5 py-0.5 rounded-full">{{ repeatLabel(todo) }}</span>
            <span v-else-if="todo.source === 'weekly'" class="text-[10px] text-purple-500 bg-purple-500/10 px-1.5 py-0.5 rounded-full">{{ repeatLabel(todo) }}</span>
            <span v-else-if="todo.source === 'manual'" class="text-[10px] text-green-500 bg-green-500/10 px-1.5 py-0.5 rounded-full">手动</span>
            <span v-if="todo.phase_name" class="text-[10px] text-muted-foreground bg-muted px-1.5 py-0.5 rounded-full max-w-[80px] truncate">{{ todo.phase_name }}</span>
            <div class="flex items-center gap-0.5 opacity-0 group-hover/item:opacity-100 transition-opacity">
              <button @click="openEditTodo(todo)"
                class="p-1 rounded hover:bg-muted"><svg class="h-3 w-3 text-muted-foreground" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg></button>
              <button @click="deleteDailyClick(todo)" class="p-1 rounded hover:bg-red-50"><svg class="h-3 w-3 text-red-400" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 6h18M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg></button>
            </div>
          </div>
        </div>
      </div>

      <!-- Current Phase -->
      <div v-if="currentPhase" class="mt-4 p-3 rounded-lg border border-border bg-card">
        <div class="flex items-center justify-between">
          <div class="flex items-center gap-2">
            <div class="w-1.5 h-6 rounded-full bg-blue-500"></div>
            <div>
              <p class="text-xs font-medium">{{ currentPhase.name }}</p>
              <p class="text-[10px] text-muted-foreground">{{ currentPhase.start_date }} ~ {{ currentPhase.end_date }}</p>
            </div>
          </div>
          <div class="text-right"><span class="text-xs font-semibold">{{ Math.round((currentPhase.progress || 0) * 100) }}%</span><span class="text-[10px] text-muted-foreground ml-1">进度</span></div>
        </div>
      </div>

      <!-- Milestones -->
      <div v-if="currentMilestones.length > 0" class="mt-4 rounded-lg border border-border bg-card overflow-hidden">
        <div class="flex items-center gap-2 px-4 py-2.5 border-b border-border">
          <svg class="h-3.5 w-3.5 text-muted-foreground" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
          <h3 class="font-medium text-xs">关键节点</h3>
          <span class="text-[10px] text-muted-foreground ml-auto">{{ currentMilestones.length }} 个</span>
        </div>
        <div class="divide-y divide-border max-h-48 overflow-y-auto">
          <div v-for="(m, i) in currentMilestones" :key="i" class="flex items-start gap-2.5 px-4 py-2.5">
            <span class="mt-0.5 text-xs">{{ m.highlighted ? '📌' : '📍' }}</span>
            <div class="min-w-0 flex-1">
              <p class="text-xs" :class="m.highlighted ? 'font-semibold text-red-600' : 'font-medium'">{{ m.title }}</p>
              <p class="text-[10px] text-muted-foreground">{{ m.date }} — {{ m.description }}</p>
            </div>
            <span v-if="m.highlighted" class="text-[9px] text-red-500 bg-red-500/10 px-1.5 py-0.5 rounded-full">重要</span>
          </div>
        </div>
      </div>

      <!-- Legend -->
      <div class="mt-4 flex flex-wrap gap-x-4 gap-y-1 text-[10px] text-muted-foreground">
        <div class="flex items-center gap-1.5"><div class="w-3 h-3 rounded-full bg-gray-600/30 ring-1 ring-gray-400/30"></div><span>今天</span></div>
        <div class="flex items-center gap-1.5"><div class="w-2.5 h-2.5 rounded bg-red-100 ring-1 ring-red-300"></div><span>重要节点</span></div>
        <div class="flex items-center gap-1.5"><svg class="h-3 w-3 text-green-500" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg><span>已办</span></div>
        <div class="flex items-center gap-1.5"><svg class="h-3 w-3 text-muted-foreground" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/></svg><span>待办</span></div>
      </div>

      <!-- Create Modal -->
      <div v-if="creatingDate" class="fixed inset-0 z-50 flex items-center justify-center bg-black/40" @click="creatingDate = null">
        <div class="bg-card border border-border rounded-xl p-6 w-full max-w-md mx-4 shadow-xl" @click.stop>
          <div class="flex items-center justify-between mb-4">
            <h3 class="font-semibold">新建任务</h3>
            <button @click="creatingDate = null" class="p-1 hover:bg-muted rounded"><svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18M6 6l12 12"/></svg></button>
          </div>
          <!-- v2.4: 任务类型切换 -->
          <div class="flex gap-1 mb-3 p-0.5 rounded-lg bg-muted w-fit">
            <button v-for="opt in taskTypeOptions" :key="opt.value" @click="newTodoIsPlan=opt.value==='plan'"
              :class="['px-3 py-1 rounded-md text-xs transition-colors', (newTodoIsPlan ? 'plan' : 'manual')===opt.value ? 'bg-background shadow-sm font-medium' : 'text-muted-foreground hover:text-foreground']">{{ opt.label }}</button>
          </div>
          <input v-model="newTodoTitle" @keyup.enter="handleCreateTodo" placeholder="任务名称" autofocus class="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-3" />
          <div class="flex gap-2 mb-3">
            <button v-for="p in ['P0','P1','P2']" :key="p" @click="newTodoPriority=p"
              :class="['px-3 py-1.5 rounded-md text-sm border transition-colors', newTodoPriority === p ? 'bg-primary text-primary-foreground border-primary' : 'border-border hover:bg-muted']">{{ p }}</button>
          </div>
          <select v-model="newTodoStage" class="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-3">
            <option value="">所属阶段（选填）</option>
            <option v-for="s in stageOptions" :key="s" :value="s">{{ s }}</option>
          </select>
          <label class="text-xs text-muted-foreground block mb-1">预计时长（分钟，选填）</label>
          <input v-model="newTodoMinutes" type="number" min="0" step="5" placeholder="0" class="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-3" />
          <label class="text-xs text-muted-foreground block mb-1">起始日期</label>
          <input v-model="newTodoStartDate" type="date" class="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-3" />
          <label class="text-xs text-muted-foreground block mb-1">截止日期</label>
          <input v-model="newTodoDate" type="date" class="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-4" />
          <!-- v2.4: 重复周期选择器（仅规划任务） -->
          <div v-if="newTodoIsPlan" class="border-t border-border pt-3 mb-4">
            <div class="flex flex-wrap gap-1.5 mb-2">
              <span class="text-[10px] text-muted-foreground self-center mr-1">🔄 重复：</span>
              <button v-for="opt in repeatOptions" :key="opt.value" @click="newRepeatType=opt.value"
                :class="['px-2 py-0.5 rounded text-[10px] border transition-colors', newRepeatType===opt.value ? 'bg-primary/80 text-primary-foreground border-primary' : 'border-border text-muted-foreground hover:bg-muted']">{{ opt.label }}</button>
            </div>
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
          <div class="flex gap-2">
            <button @click="handleCreateTodo" :disabled="!newTodoTitle.trim()" class="flex-1 px-4 py-2.5 rounded-lg bg-primary text-primary-foreground hover:bg-primary/90 text-sm font-medium disabled:opacity-40">创建</button>
            <button @click="creatingDate = null" class="px-4 py-2.5 rounded-lg border border-border hover:bg-muted text-sm">取消</button>
          </div>
        </div>
      </div>

      <!-- Edit Modal (v2.4: 显示重复周期） -->
      <div v-if="editingTodo" class="fixed inset-0 z-50 flex items-center justify-center bg-black/40" @click="editingTodo = null">
        <div class="bg-card rounded-xl p-5 w-80 shadow-xl border border-border" @click.stop>
          <div class="flex items-center justify-between mb-3"><h4 class="font-medium text-sm">编辑任务</h4><button @click="editingTodo = null" class="p-1 rounded hover:bg-muted"><svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18M6 6l12 12"/></svg></button></div>
          <input v-model="editTodoTitle" @keyup.enter="handleEditTodo" placeholder="任务名称" autofocus class="w-full px-3 py-2 rounded-md border border-border bg-background text-sm outline-none focus:ring-2 focus:ring-primary/30 mb-3" />
          <input v-model="editTodoMinutes" type="number" min="0" step="5" placeholder="预计分钟" class="w-full px-3 py-2 rounded-md border border-border bg-background text-sm outline-none focus:ring-2 focus:ring-primary/30 mb-3" />
          <!-- v2.4: 规划任务编辑时显示重复周期选择 -->
          <div v-if="editingTodo && editingTodo.source !== 'manual'" class="border-t border-border pt-3 mb-3">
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
          <div class="flex justify-between">
            <button v-if="editingTodo.source === 'manual'" @click="if(confirm('删除「'+editingTodo.title+'」？')){handleDeleteTodo(editingTodo.id);editingTodo=null}" class="px-3 py-1.5 text-xs rounded-md text-red-500 hover:bg-red-50">删除</button>
            <span v-else></span>
            <div class="flex gap-2">
              <button @click="editingTodo = null" class="px-3 py-1.5 text-xs rounded-md border border-border hover:bg-muted">取消</button>
              <button @click="handleEditTodo" :disabled="!editTodoTitle.trim()" class="px-3 py-1.5 text-xs rounded-md bg-primary text-primary-foreground hover:opacity-90 disabled:opacity-40">保存</button>
            </div>
          </div>
        </div>
      </div>

      <!-- Delete Daily Modal -->
      <div v-if="deletingDailyTask" class="fixed inset-0 z-50 flex items-center justify-center bg-black/40" @click="deletingDailyTask = null">
        <div class="bg-card rounded-xl p-5 w-80 shadow-xl border border-border" @click.stop>
          <div class="flex items-center justify-between mb-3"><h4 class="font-medium text-sm">删除每日任务</h4><button @click="deletingDailyTask = null" class="p-1 rounded hover:bg-muted"><svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18M6 6l12 12"/></svg></button></div>
          <p class="text-xs text-muted-foreground mb-4">确定要删除「{{ deletingDailyTask.title }}」？该任务为每日重复任务，请选择删除范围：</p>
          <div class="flex flex-col gap-2">
            <button @click="handleDeleteDailyTask('today')" class="w-full px-4 py-2.5 rounded-lg border border-border text-sm hover:bg-muted text-left"><span class="font-medium">仅删除当日</span><p class="text-[10px] text-muted-foreground mt-0.5">只在 {{ deletingDailyTask.date }} 隐藏该任务，后续日期不受影响</p></button>
            <button @click="handleDeleteDailyTask('future')" class="w-full px-4 py-2.5 rounded-lg border border-border text-sm hover:bg-red-50 text-left"><span class="font-medium text-red-500">删除后续所有</span><p class="text-[10px] text-muted-foreground mt-0.5">从 {{ deletingDailyTask.date }} 到阶段结束全部隐藏</p></button>
            <button @click="deletingDailyTask = null" class="w-full px-4 py-2 rounded-lg text-xs text-muted-foreground hover:bg-muted mt-1">取消</button>
          </div>
        </div>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, computed, onMounted } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { calendarApi, planningApi, todoApi } from "@/api/index.js"
import { getLocalDateStr } from "@/utils/helpers.js"

const viewMode = ref("default")
const data = ref(null); const loading = ref(true)
const currentMonth = ref(new Date())
const todayStr = getLocalDateStr()
const selectedDay = ref(null); const dayTodos = ref([])
const togglingIds = ref(new Set())
const creatingDate = ref(null); const newTodoTitle = ref(""); const newTodoPriority = ref("P1")
const newTodoStage = ref(""); const newTodoDate = ref(""); const newTodoStartDate = ref(""); const newTodoMinutes = ref("")
const editingTodo = ref(null); const editTodoTitle = ref(""); const editTodoMinutes = ref("")
const deletingDailyTask = ref(null)
// v2.4: 重复周期
const newTodoIsPlan = ref(false)
const newRepeatType = ref("daily")
const newRepeatIntervalDays = ref(3)
const newRepeatMonthDay = ref(1)
const editRepeatType = ref("daily")
const editRepeatIntervalDays = ref(3)
const editRepeatMonthDay = ref(1)
const taskTypeOptions = [{value:"manual",label:"手动任务"},{value:"plan",label:"规划任务"}]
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
const weekDays = ["日","一","二","三","四","五","六"]

const phases = computed(() => data.value?.phases ?? [])
const allMilestones = computed(() => data.value?.milestones ?? [])
const dailyTasks = computed(() => data.value?.daily_tasks ?? [])
const stageOptions = computed(() => {
  const names = phases.value.map(p => p.name).filter(Boolean)
  return names.includes("其他") ? names : [...names, "其他"]
})

const currentPhase = computed(() => phases.value.find(p => p.start_date && p.end_date && todayStr >= p.start_date && todayStr <= p.end_date))

const currentMilestones = computed(() => {
  if (!currentPhase.value) return []
  return allMilestones.value.filter(m => {
    if (!m.date) return false
    const sd = String(currentPhase.value.start_date).substring(0,10)
    const ed = String(currentPhase.value.end_date).substring(0,10)
    return m.date >= sd && m.date <= ed
  })
})

const highlightedMilestones = computed(() => currentMilestones.value.filter(m => m.highlighted))
const highlightedDateSet = computed(() => new Set(highlightedMilestones.value.map(m => m.date)))

const year = computed(() => currentMonth.value.getFullYear())
const month = computed(() => currentMonth.value.getMonth())
const monthLabel = computed(() => year.value + "年" + (month.value + 1) + "月")
const daysInMonth = computed(() => new Date(year.value, month.value + 1, 0).getDate())
const firstDayOfWeek = computed(() => new Date(year.value, month.value, 1).getDay())

function fmtDate(d) {
  return year.value + "-" + String(month.value + 1).padStart(2, "0") + "-" + String(d).padStart(2, "0")
}
function prevMonth() { currentMonth.value = new Date(year.value, month.value - 1, 1) }
function nextMonth() { currentMonth.value = new Date(year.value, month.value + 1, 1) }

function getDayStyle(dateStr) {
  if (dateStr === todayStr) return "bg-gray-600/20 dark:bg-gray-500/20 ring-1 ring-gray-400/30"
  if (highlightedDateSet.value.has(dateStr)) return "bg-red-50 dark:bg-red-950/20 ring-1 ring-red-300"
  if (selectedDay.value === dateStr) return "ring-1 ring-gray-400/50 bg-gray-100 dark:bg-gray-800/50"
  return "hover:bg-gray-100 dark:hover:bg-gray-800/30"
}
function getDayNumStyle(dateStr) {
  if (dateStr === todayStr) return "bg-gray-600 dark:bg-gray-500 text-white font-medium"
  if (highlightedDateSet.value.has(dateStr)) return "text-red-700 dark:text-red-300 font-medium"
  if (selectedDay.value === dateStr) return "font-medium"
  return "text-gray-700 dark:text-gray-300"
}

function getDayData(dateStr) { return dailyTasks.value.find(t => t.date === dateStr) }

function handleDayClick(dateStr) {
  const found = getDayData(dateStr)
  if (found?.items?.length) { selectedDay.value = dateStr === selectedDay.value ? null : dateStr; dayTodos.value = found.items }
  else { selectedDay.value = dateStr === selectedDay.value ? null : dateStr; dayTodos.value = [] }
}

async function toggleCompletion(todo) {
  if (todo.source === "manual") {
    try {
      await todoApi.complete(todo.id)
      const res = await calendarApi.getPhases()
      if (res.data) { data.value = res.data; refreshDayTodos(res.data) }
    } catch {}
    return
  }
  if (!todo.plan_task_id) return
  const id = new Set(togglingIds.value); id.add(todo.plan_task_id || ""); togglingIds.value = id
  try {
    await calendarApi.toggleCompletion(todo.plan_task_id, !todo.completed, selectedDay.value)
    const res = await calendarApi.getPhases()
    if (res.data) { data.value = res.data; refreshDayTodos(res.data) }
  } catch {}
  const id2 = new Set(togglingIds.value); id2.delete(todo.plan_task_id || ""); togglingIds.value = id2
}

function refreshDayTodos(newData) {
  if (selectedDay.value) {
    const d = (newData.daily_tasks || []).find(t => t.date === selectedDay.value)
    if (d) dayTodos.value = d.items || []
  }
}

function openCreateTodo(dateStr) {
  creatingDate.value = dateStr
  newTodoTitle.value = ""
  newTodoPriority.value = "P1"
  newTodoStage.value = ""
  newTodoDate.value = dateStr
  newTodoStartDate.value = dateStr
  newTodoMinutes.value = ""
}

async function handleCreateTodo() {
  if (!creatingDate.value || !newTodoTitle.value.trim()) return
  try {
    const minutes = parseInt(newTodoMinutes.value) || 0
    const dueDate = newTodoDate.value || creatingDate.value
    const startDate = newTodoStartDate.value || dueDate
    if (newTodoIsPlan.value) {
      // v2.4: 创建规划任务（含重复周期）
      let repeatType = null
      let repeatConfig = null
      if (newRepeatType.value !== 'daily') {
        repeatType = newRepeatType.value
        if (repeatType === 'interval') {
          repeatConfig = JSON.stringify({ interval_days: parseInt(newRepeatIntervalDays.value) || 3 })
        } else if (repeatType === 'monthly') {
          repeatConfig = JSON.stringify({ month_day: parseInt(newRepeatMonthDay.value) || 1 })
        }
      }
      // 获取当前活跃规划的 phaseId
      const planRes = await planningApi.getCurrent()
      let phaseId = ''
      if (planRes.code === 200 && planRes.data) {
        const phases = planRes.data.phases || []
        const currentPhase = phases.find(p => p.startDate && p.endDate && dueDate >= p.startDate && dueDate <= p.endDate)
        if (currentPhase) phaseId = currentPhase.phaseId || ''
        if (!phaseId && phases.length > 0) phaseId = phases[0].phaseId || ''
      }
      await planningApi.createTask({
        phaseId,
        planId: planRes.data?.planId || '',
        title: newTodoTitle.value.trim(),
        taskCategory: 'daily_recurring',
        priority: newTodoPriority.value,
        estimatedMinutes: minutes > 0 ? minutes : undefined,
        effectiveStartDate: startDate !== dueDate ? startDate : undefined,
        repeatType,
        repeatConfig,
      })
    } else {
      // 手动任务
      await todoApi.create({
        title: newTodoTitle.value.trim(),
        priority: newTodoPriority.value,
        stage: newTodoStage.value || undefined,
        source: "manual",
        due_date: dueDate,
        start_date: startDate !== dueDate ? startDate : undefined,
        estimated_minutes: minutes > 0 ? String(minutes) : undefined,
      })
    }
    creatingDate.value = null; newTodoTitle.value = ""; newTodoPriority.value = "P1"
    newTodoStage.value = ""; newTodoDate.value = ""; newTodoStartDate.value = ""; newTodoMinutes.value = ""
    newTodoIsPlan.value = false; newRepeatType.value = "daily"
    selectedDay.value = dueDate
    const res = await calendarApi.getPhases()
    if (res.data) { data.value = res.data; refreshDayTodos(res.data) }
  } catch {}
}

function openEditTodo(todo) {
  editingTodo.value = {
    id: todo.id,
    planTaskId: todo.plan_task_id,
    source: todo.source,
    title: todo.title,
    date: selectedDay.value,
    repeatType: todo.repeat_type || todo.repeatType || "",
    repeatConfig: todo.repeat_config || todo.repeatConfig || "",
  }
  editTodoTitle.value = todo.title || ""
  editTodoMinutes.value = todo.estimated_minutes != null ? String(todo.estimated_minutes) : ""
  // v2.4: 初始化重复周期编辑值
  const rt = editingTodo.value.repeatType || "daily"
  editRepeatType.value = rt
  if (rt === 'interval' && editingTodo.value.repeatConfig) {
    try { const cfg = JSON.parse(editingTodo.value.repeatConfig); editRepeatIntervalDays.value = cfg.interval_days || 3 } catch {}
  } else if (rt === 'monthly' && editingTodo.value.repeatConfig) {
    try { const cfg = JSON.parse(editingTodo.value.repeatConfig); editRepeatMonthDay.value = cfg.month_day || 1 } catch {}
  }
}

async function handleEditTodo() {
  if (!editingTodo.value || !editTodoTitle.value.trim()) return
  try {
    const minutes = parseInt(editTodoMinutes.value)
    const hasMinutes = Number.isFinite(minutes) && minutes >= 0
    if (editingTodo.value.source === "manual") {
      await todoApi.update(editingTodo.value.id, {
        title: editTodoTitle.value.trim(),
        estimated_minutes: hasMinutes ? String(minutes) : undefined,
      })
    } else if (editingTodo.value.planTaskId) {
      // v2.4: 编辑时同步重复周期
      const body = {
        taskId: editingTodo.value.planTaskId,
        title: editTodoTitle.value.trim(),
        estimatedMinutes: hasMinutes ? minutes : undefined,
      }
      // 仅当重复周期有变化时发送
      const rt = editRepeatType.value
      if (rt !== (editingTodo.value.repeatType || 'daily')) {
        body.repeatType = rt
        if (rt === 'interval') {
          body.repeatConfig = JSON.stringify({ interval_days: parseInt(editRepeatIntervalDays.value) || 3 })
        } else if (rt === 'monthly') {
          body.repeatConfig = JSON.stringify({ month_day: parseInt(editRepeatMonthDay.value) || 1 })
        }
      }
      await planningApi.updateTask(body)
    }
    editingTodo.value = null; editTodoTitle.value = ""
    editTodoMinutes.value = ""
    const res = await calendarApi.getPhases()
    if (res.data) { data.value = res.data; refreshDayTodos(res.data) }
  } catch {}
}

async function handleDeleteTodo(todoId) {
  try {
    await todoApi.delete(todoId)
    const res = await calendarApi.getPhases()
    if (res.data) { data.value = res.data; refreshDayTodos(res.data) }
  } catch {}
}

function deleteDailyClick(todo) {
  if (isPlanningTodo(todo)) deletingDailyTask.value = { planTaskId: todo.plan_task_id || todo.id, title: todo.title, date: selectedDay.value }
  else if (confirm("删除「" + todo.title + "」？")) handleDeleteTodo(todo.id)
}

function isPlanningTodo(todo) {
  return todo?.source === "daily_recurring" || todo?.source === "weekly" || todo?.source === "planning"
}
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

async function handleDeleteDailyTask(scope) {
  if (!deletingDailyTask.value) return
  try {
    await calendarApi.ignoreDailyTask(deletingDailyTask.value.planTaskId, deletingDailyTask.value.date, scope)
    deletingDailyTask.value = null
    const res = await calendarApi.getPhases()
    if (res.data) { data.value = res.data; refreshDayTodos(res.data) }
  } catch {}
}

onMounted(async () => {
  try {
    const res = await calendarApi.getPhases()
    if (res.data) data.value = res.data
  } catch {} finally { loading.value = false }
})
</script>
