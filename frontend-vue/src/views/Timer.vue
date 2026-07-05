<template>
  <AppLayout>
    <div v-if="!isLoggedIn" class="p-6 text-center py-20">
      <svg class="h-12 w-12 mx-auto mb-4 text-muted-foreground" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
      <h2 class="text-lg font-semibold mb-2">请先登录</h2>
      <p class="text-sm text-muted-foreground">登录后即可使用番茄钟功能</p>
    </div>
    <div v-else class="p-6 max-w-3xl mx-auto">
      <!-- Header -->
      <div class="mb-6">
        <div class="flex items-center gap-2 mb-1">
          <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
          <h1 class="text-xl font-semibold">番茄钟</h1>
        </div>
        <p class="text-sm text-muted-foreground">专注计时，自动记录学习数据</p>
      </div>

      <!-- Today Stats -->
      <div class="grid grid-cols-3 gap-3 mb-6">
        <div class="p-3 rounded-lg border border-border bg-card">
          <div class="flex items-center gap-2 text-sm text-muted-foreground mb-1">
            <svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
            <span>完成番茄</span>
          </div>
          <div class="text-xl font-bold">{{ completedCount }} 个</div>
        </div>
        <div class="p-3 rounded-lg border border-border bg-card">
          <div class="flex items-center gap-2 text-sm text-muted-foreground mb-1">
            <svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 22h16a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2H8a2 2 0 0 0-2 2v16a2 2 0 0 1-2 2Zm0 0a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2h2"/></svg>
            <span>专注时长</span>
          </div>
          <div class="text-xl font-bold">{{ totalMinutes }} 分钟</div>
        </div>
        <div class="p-3 rounded-lg border border-border bg-card">
          <div class="flex items-center gap-2 text-sm text-muted-foreground mb-1">
            <svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M8.5 14.5A2.5 2.5 0 0 0 11 12c0-1.38-.5-2-1-3-1.072-2.143-.224-4.054 2-6 .5 2.5 2 4.9 4 6.5 2 1.6 3 3.5 3 5.5a7 7 0 1 1-14 0c0-1.153.433-2.294 1-3a2.5 2.5 0 0 0 2.5 2.5z"/></svg>
            <span>连续完成</span>
          </div>
          <div class="text-xl font-bold">{{ streakCount }} 个</div>
        </div>
      </div>

      <!-- Timer + Controls -->
      <div class="grid grid-cols-1 md:grid-cols-2 gap-6 mb-8">
        <!-- Timer Display -->
        <div class="p-8 rounded-xl border border-border bg-card text-center">
          <div v-if="loading" class="py-8 flex items-center justify-center">
            <svg class="h-6 w-6 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg>
          </div>
          <template v-else>
            <div class="text-5xl font-bold mb-6 font-mono tracking-wider">{{ formatTime(timer ? remaining : duration * 60) }}</div>
            <p v-if="timer?.task_name" class="text-sm text-muted-foreground mb-4">{{ timer.task_name }}</p>
            <div class="flex items-center justify-center gap-3">
              <template v-if="timer">
                <template v-if="timer.status === 'running'">
                  <button @click="handlePause" class="p-3 rounded-lg bg-yellow-500 text-white hover:bg-yellow-600" title="暂停">
                    <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="6" y="4" width="4" height="16"/><rect x="14" y="4" width="4" height="16"/></svg>
                  </button>
                  <button @click="handleComplete" class="p-3 rounded-lg bg-green-600 text-white hover:bg-green-700" title="完成">
                    <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                  </button>
                  <button @click="handleCancel" class="p-3 rounded-lg border border-red-200 text-red-500 hover:bg-red-50" title="取消计时">✕</button>
                </template>
                <template v-else-if="timer.status === 'paused'">
                  <button @click="handleResume" class="p-3 rounded-lg bg-primary text-primary-foreground hover:bg-primary/90" title="继续">
                    <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="5 3 19 12 5 21 5 3"/></svg>
                  </button>
                  <button @click="handleComplete" class="p-3 rounded-lg bg-green-600 text-white hover:bg-green-700" title="完成">
                    <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                  </button>
                </template>
                <button @click="handleReset" class="p-3 rounded-lg border border-border hover:bg-muted" title="重置">
                  <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M23 4v6h-6"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
                </button>
              </template>
              <button v-else-if="!showForm" @click="showForm = true"
                class="flex items-center gap-2 px-6 py-3 rounded-lg bg-primary text-primary-foreground hover:bg-primary/90">
                <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="5 3 19 12 5 21 5 3"/></svg>
                <span>开始专注</span>
              </button>
            </div>
          </template>
        </div>

        <!-- Start Form -->
        <div class="p-5 rounded-xl border border-border bg-card">
          <div v-if="showForm && !timer">
            <label class="text-sm font-medium mb-3 block flex items-center gap-2">
              <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 22h16a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2H8a2 2 0 0 0-2 2v16a2 2 0 0 1-2 2Zm0 0a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2h2"/></svg>
              关联规划任务
            </label>
            <select v-model="taskId" @change="onTaskSelect" class="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-4">
              <option value="">无关联（手动输入）</option>
              <option v-for="t in planTasks" :key="t.taskId" :value="t.taskId">{{ t.title }} ({{ t.phaseName }})</option>
            </select>
            <label class="text-sm font-medium mb-3 block flex items-center gap-2">
              <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
              任务名称
            </label>
            <input v-model="taskName" :placeholder="taskId ? (planTasks.find(t=>t.taskId===taskId)?.title || '学习内容') : '学习内容（选填）'"
              class="w-full px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-3" />
            <label class="text-sm font-medium mb-2 block">时长（分钟）</label>
            <div class="flex flex-wrap gap-2 mb-2">
              <button v-for="m in [15,25,30,45,60]" :key="m" @click="duration=m;showCustom=false;customDuration=''"
                :class="['px-3 py-1.5 rounded-md text-sm border transition-colors', duration === m && !showCustom ? 'bg-primary text-primary-foreground border-primary' : 'border-border hover:bg-muted']">{{ m }}分</button>
              <button @click="showCustom=true;customDuration=''" :class="['px-3 py-1.5 rounded-md text-sm border transition-colors', showCustom ? 'bg-primary text-primary-foreground border-primary' : 'border-border hover:bg-muted']">自定义</button>
            </div>
            <input v-if="showCustom" v-model="customDuration" @input="onCustomDuration" type="number" min="1" max="999" placeholder="输入分钟数（1-999）"
              class="w-full px-3 py-1.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring mb-2" />
            <div class="flex gap-2">
              <button @click="handleStart" class="flex items-center gap-2 px-4 py-2.5 rounded-lg bg-primary text-primary-foreground hover:bg-primary/90 text-sm">
                <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="5 3 19 12 5 21 5 3"/></svg>
                <span>开始 {{ duration }}分钟</span>
              </button>
              <button @click="showForm = false" class="px-4 py-2.5 rounded-lg border border-border hover:bg-muted text-sm">取消</button>
            </div>
          </div>
          <div v-else-if="timer?.task_name">
            <label class="text-sm font-medium mb-3 block flex items-center gap-2">
              <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
              当前专注
            </label>
            <div class="p-3 rounded-md bg-primary/5 border border-primary/10">
              <p class="text-xs text-muted-foreground">任务</p>
              <p class="text-sm font-medium">{{ timer.task_name }}</p>
              <span v-if="timer.tag" class="inline-block mt-1 text-xs px-2 py-0.5 rounded-full bg-muted">{{ timer.tag }}</span>
            </div>
          </div>
          <div v-else class="text-center py-8 text-muted-foreground">
            <svg class="h-8 w-8 mx-auto mb-2 opacity-50" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
            <p class="text-sm">点击「开始专注」开始计时</p>
          </div>
        </div>
      </div>

      <!-- Session History -->
      <div>
        <div class="flex items-center justify-between mb-3">
          <h2 class="text-sm font-medium">今日记录</h2>
          <span class="text-xs text-muted-foreground">共 {{ today?.sessions?.length ?? 0 }} 条</span>
        </div>
        <div class="space-y-2">
          <div v-if="!today || today.sessions.length === 0" class="text-center py-8 text-muted-foreground">
            <svg class="h-8 w-8 mx-auto mb-2 opacity-50" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
            <p class="text-sm">暂无今日记录</p>
          </div>
          <div v-for="s in today?.sessions" :key="s.record_id"
            class="flex items-center justify-between p-3 rounded-md border border-border bg-card">
            <div class="flex items-center gap-3">
              <div class="p-1 rounded" :class="s.status === 'completed' ? 'bg-green-500/10' : 'bg-yellow-500/10'">
                <svg v-if="s.status === 'completed'" class="h-3 w-3 text-green-600" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                <svg v-else class="h-3 w-3 text-yellow-600" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
              </div>
              <div>
                <p class="text-sm font-medium">{{ s.task_name || '未命名任务' }}</p>
                <p class="text-xs text-muted-foreground mt-0.5">{{ s.completed_at ? new Date(s.completed_at).toLocaleTimeString('zh-CN',{hour:'2-digit',minute:'2-digit'}) : '' }}</p>
              </div>
            </div>
            <div class="flex items-center gap-2">
              <span class="text-sm text-muted-foreground">{{ formatTime(s.duration_seconds) }}</span>
              <span class="px-2 py-0.5 rounded text-xs" :class="s.status === 'completed' ? 'bg-green-500/10 text-green-600' : 'bg-yellow-500/10 text-yellow-600'">{{ s.status === 'completed' ? '完成' : '中断' }}</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { useAuthStore } from "@/store/index.js"
import { timerApi, todoApi } from "@/api/index.js"
import { playTimerBell } from "@/utils/helpers.js"

const auth = useAuthStore()
const isLoggedIn = computed(() => auth.isLoggedIn)
const timer = ref(null); const remaining = ref(0); const loading = ref(true)
const today = ref(null); const taskName = ref(""); const taskId = ref(""); const duration = ref(25)
const customDuration = ref(""); const showCustom = ref(false); const showForm = ref(false)
const planTasks = ref([])
let pollInterval = null; let countdownInterval = null
const actionRef = ref(false)

const completedCount = computed(() => today.value?.summary?.completed_count ?? 0)
const totalMinutes = computed(() => today.value?.summary?.total_minutes ?? 0)
const streakCount = computed(() => today.value?.summary?.streak_count ?? 0)

function formatTime(seconds) {
  if (seconds <= 0) return "00:00"
  return String(Math.floor(seconds/60)).padStart(2,"0") + ":" + String(seconds%60).padStart(2,"0")
}

function onTaskSelect() {
  const t = planTasks.value.find(t => t.taskId === taskId.value)
  if (t) taskName.value = t.title
}
function onCustomDuration() {
  const n = parseInt(customDuration.value)
  if (n > 0 && n <= 999) duration.value = n
}

async function fetchCurrent() {
  try {
    const res = await timerApi.getCurrent()
    if (res.code === 200 && res.data) { timer.value = res.data; remaining.value = res.data.remaining_seconds }
    else { timer.value = null; remaining.value = 0 }
  } catch { timer.value = null; remaining.value = 0 }
  finally { loading.value = false }
}
async function fetchToday() {
  const res = await timerApi.getToday()
  if (res.code === 200 && res.data) today.value = res.data
}

async function handleStart() {
  actionRef.value = true
  const finalName = taskName.value.trim() || (taskId.value ? planTasks.value.find(t => t.taskId === taskId.value)?.title : "专注学习")
  const res = await timerApi.start({ task_name: finalName, task_id: taskId.value || undefined, duration_minutes: duration.value })
  actionRef.value = false
  if (res.code === 200 && res.data) { timer.value = res.data; remaining.value = res.data.remaining_seconds; showForm.value = false }
}
async function handlePause() {
  if (!timer.value) return
  // 清除本地倒计时，防止 pause 期间仍递减 remaining
  if (countdownInterval) { clearInterval(countdownInterval); countdownInterval = null }
  actionRef.value = true
  const res = await timerApi.pause(timer.value.timer_id)
  actionRef.value = false
  if (res.code === 200 && res.data) { timer.value = res.data; remaining.value = res.data.remaining_seconds }
}
async function handleResume() { if (!timer.value) return; actionRef.value = true; const res = await timerApi.resume(timer.value.timer_id); actionRef.value = false; if (res.code === 200 && res.data) { timer.value = res.data; remaining.value = res.data.remaining_seconds } }
async function handleComplete() { if (!timer.value) return; actionRef.value = true; await timerApi.complete(timer.value.timer_id); actionRef.value = false; timer.value = null; remaining.value = 0; taskName.value = ""; fetchToday() }
async function handleCancel() { if (!timer.value) return; actionRef.value = true; await timerApi.complete(timer.value.timer_id); actionRef.value = false; timer.value = null; remaining.value = 0; taskName.value = ""; duration.value = 25; fetchToday() }
async function handleReset() { if (timer.value) { await timerApi.complete(timer.value.timer_id) }; timer.value = null; remaining.value = 0; taskName.value = ""; duration.value = 25; fetchToday() }

function handleVisibilityChange() {
  if (document.visibilityState === "visible" && isLoggedIn.value) { fetchCurrent(); fetchToday() }
}

watch(showForm, async (v) => {
  if (v && isLoggedIn.value) {
    try {
      const res = await todoApi.list({ source: "all", date: new Date().toISOString().substring(0,10) })
      if (res.code === 200 && res.data) {
        planTasks.value = (res.data.todos || []).map(t => ({ taskId: t.plan_task_id || t.todo_id || "", title: t.title || "", phaseName: t.stage || "" }))
      }
    } catch {}
  }
})

watch(() => timer.value?.status, () => {
  if (countdownInterval) clearInterval(countdownInterval)
  if (!timer.value || timer.value.status !== "running") return
  countdownInterval = setInterval(() => {
    remaining.value = Math.max(0, remaining.value - 1)
    if (remaining.value <= 0) {
      playTimerBell()
      fetchCurrent().then(() => fetchToday())
    }
  }, 1000)
})

onMounted(() => {
  auth.restoreSession()
  if (isLoggedIn.value) {
    fetchCurrent().then(() => fetchToday())
    pollInterval = setInterval(() => { if (!actionRef.value) fetchCurrent() }, 2000)
  } else {
    loading.value = false
  }
  document.addEventListener("visibilitychange", handleVisibilityChange)
  document.addEventListener("visibilitychange", handleVisibilityChange)
})

onUnmounted(() => {
  if (pollInterval) clearInterval(pollInterval)
  if (countdownInterval) clearInterval(countdownInterval)
  document.removeEventListener("visibilitychange", handleVisibilityChange)
})
</script>
