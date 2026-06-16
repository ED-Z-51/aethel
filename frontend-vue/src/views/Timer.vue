<template>
  <AppLayout>
    <div class="p-6 max-w-2xl mx-auto space-y-6">
      <h1 class="text-xl font-bold">番茄钟</h1>
      <div class="p-6 border border-border rounded-lg bg-card text-center space-y-4">
        <div class="text-5xl font-bold tabular-nums" :class="timerStatus === 'running' ? 'text-green-600' : timerStatus === 'paused' ? 'text-amber-600' : ''">
          {{ displayTime }}
        </div>
        <p class="text-sm text-muted-foreground">{{ taskName || "专注进行中" }}</p>
        <div class="flex justify-center gap-3">
          <button v-if="!timerStatus || timerStatus === 'completed'" @click="showStartPanel = true"
            class="px-6 py-2 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90">
            开始
          </button>
          <button v-if="timerStatus === 'running'" @click="handlePause"
            class="px-6 py-2 rounded-md bg-amber-600 text-white text-sm hover:bg-amber-700">
            暂停
          </button>
          <button v-if="timerStatus === 'paused'" @click="handleResume"
            class="px-6 py-2 rounded-md bg-green-600 text-white text-sm hover:bg-green-700">
            继续
          </button>
          <button v-if="timerStatus === 'running' || timerStatus === 'paused'" @click="handleComplete"
            class="px-6 py-2 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90">
            完成
          </button>
        </div>
      </div>
      <!-- 今日记录 -->
      <div class="p-4 border border-border rounded-lg bg-card">
        <h2 class="text-sm font-medium mb-3">今日记录</h2>
        <div v-if="todayData?.sessions?.length" class="space-y-1">
          <div v-for="s in todayData.sessions" :key="s.record_id" class="flex justify-between text-xs py-1.5 border-b border-border/50 last:border-0">
            <span>{{ s.task_name || "未命名" }}</span>
            <span class="text-muted-foreground">{{ Math.round(s.duration_seconds / 60) }}min - {{ s.status === "completed" ? "?" : "?" }}</span>
          </div>
        </div>
        <p v-else class="text-xs text-muted-foreground">暂无记录</p>
      </div>
      <!-- 开始面板 -->
      <div v-if="showStartPanel" class="fixed inset-0 z-50 bg-black/30 flex items-center justify-center" @click.self="showStartPanel = false">
        <div class="bg-card border border-border rounded-xl p-6 w-full max-w-sm mx-4 space-y-4">
          <h3 class="font-medium">开始番茄钟</h3>
          <div>
            <label class="text-xs text-muted-foreground">任务名称（可选）</label>
            <input v-model="newTaskName" placeholder="专注任务"
              class="w-full mt-1 px-3 py-2 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring" />
          </div>
          <div>
            <label class="text-xs text-muted-foreground">时长（分钟）</label>
            <select v-model.number="newDuration"
              class="w-full mt-1 px-3 py-2 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring">
              <option :value="15">15 分钟</option>
              <option :value="25">25 分钟</option>
              <option :value="30">30 分钟</option>
              <option :value="45">45 分钟</option>
              <option :value="60">60 分钟</option>
            </select>
          </div>
          <div class="flex gap-2">
            <button @click="handleStart" :disabled="starting"
              class="flex-1 py-2 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 disabled:opacity-50">
              {{ starting ? "启动中..." : "开始" }}
            </button>
            <button @click="showStartPanel = false"
              class="px-4 py-2 rounded-md border border-border text-sm hover:bg-muted">
              取消
            </button>
          </div>
        </div>
      </div>
      <!-- 任务列表（快速选择） -->
      <div class="p-4 border border-border rounded-lg bg-card">
        <h2 class="text-sm font-medium mb-3">今日待办</h2>
        <div v-if="todos.length" class="space-y-1">
          <button v-for="t in todos" :key="t.todo_id" @click="selectTodo(t)"
            class="w-full text-left px-3 py-2 rounded-md hover:bg-muted transition-colors text-sm">
            {{ t.title }}
          </button>
        </div>
        <p v-else class="text-xs text-muted-foreground">暂无待办</p>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { timerApi, todoApi } from "@/api/index.js"

const showStartPanel = ref(false); const starting = ref(false)
const timerStatus = ref(""); const taskName = ref("")
const remainingSeconds = ref(0); const timerId = ref("")
const todayData = ref(null); const todos = ref([])
const newTaskName = ref(""); const newDuration = ref(25)
let pollInterval = null

const displayTime = computed(() => {
  const m = Math.floor(remainingSeconds.value / 60)
  const s = remainingSeconds.value % 60
  return String(m).padStart(2, "0") + ":" + String(s).padStart(2, "0")
})

onMounted(async () => {
  await loadCurrent(); await loadToday(); await loadTodos()
  pollInterval = setInterval(loadCurrent, 2000)
})

onUnmounted(() => { if (pollInterval) clearInterval(pollInterval) })

async function loadCurrent() {
  try {
    const res = await timerApi.getCurrent()
    if (res.code === 200 && res.data) {
      timerStatus.value = res.data.status
      taskName.value = res.data.task_name
      timerId.value = res.data.timer_id
      if (res.data.remaining_seconds != null) remainingSeconds.value = res.data.remaining_seconds
      else if (res.data.elapsed_seconds != null) remainingSeconds.value = res.data.duration_minutes * 60 - res.data.elapsed_seconds
    } else { timerStatus.value = ""; remainingSeconds.value = 0 }
  } catch { /* ignore */ }
}

async function loadToday() {
  try { const res = await timerApi.getToday(); if (res.code === 200) todayData.value = res.data }
  catch { /* ignore */ }
}

async function loadTodos() {
  try { const res = await todoApi.list({ source: "all" }); if (res.code === 200 && res.data?.todos) todos.value = res.data.todos }
  catch { /* ignore */ }
}

async function handleStart() {
  starting.value = true
  try {
    const res = await timerApi.start({ task_name: newTaskName.value || undefined, duration_minutes: newDuration.value })
    if (res.code === 200 && res.data) {
      timerStatus.value = "running"; timerId.value = res.data.timer_id
      remainingSeconds.value = res.data.duration_minutes * 60; showStartPanel.value = false; newTaskName.value = ""
    }
  } catch { /* ignore */ }
  finally { starting.value = false }
}

async function handlePause() { try { await timerApi.pause(timerId.value); timerStatus.value = "paused" } catch { /* ignore */ } }
async function handleResume() { try { const res = await timerApi.resume(timerId.value); if (res.code === 200) timerStatus.value = "running" } catch { /* ignore */ } }
async function handleComplete() { try { await timerApi.complete(timerId.value); timerStatus.value = "completed"; await loadToday(); await loadCurrent() } catch { /* ignore */ } }

function selectTodo(t) { newTaskName.value = t.title; showStartPanel.value = true }
</script>
