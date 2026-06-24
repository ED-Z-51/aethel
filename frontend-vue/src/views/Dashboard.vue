<template>
  <AppLayout>
    <div class="p-8">
      <!-- Welcome -->
      <div class="max-w-5xl mx-auto mb-8">
        <div class="flex items-center gap-2 mb-4">
          <svg class="h-5 w-5 text-muted-foreground" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9.937 15.5A2 2 0 0 0 8.5 14.063l-6.135-1.582a.5.5 0 0 1 0-.962L8.5 9.936A2 2 0 0 0 9.937 8.5l1.582-6.135a.5.5 0 0 1 .963 0L14.063 8.5A2 2 0 0 0 15.5 9.937l6.135 1.581a.5.5 0 0 1 0 .964L15.5 14.063A2 2 0 0 0 14.063 15.5l-1.582 6.135a.5.5 0 0 1-.963 0z"/></svg>
          <span class="text-sm text-muted-foreground">欢迎回来</span>
        </div>
        <h1 class="text-3xl font-bold mb-2">欢迎使用 Aethel</h1>
        <p class="text-muted-foreground">有记忆、会成长、可组队的 AI 伙伴</p>
      </div>

      <!-- Dashboard Metrics -->
      <div class="max-w-5xl mx-auto mb-10">
        <div v-if="metrics" class="space-y-6">
          <!-- 核心指标 -->
          <div class="grid grid-cols-4 gap-4">
            <div class="p-4 rounded-lg border border-border bg-card">
              <div class="p-1.5 rounded-md w-fit mb-2 bg-primary/10 text-primary">
                <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
              </div>
              <div class="text-2xl font-bold mb-0.5">{{ metrics.todayTasks.completed }}/{{ metrics.todayTasks.total }}</div>
              <div class="text-xs text-muted-foreground">今日任务 / 已完成</div>
            </div>
            <div class="p-4 rounded-lg border border-border bg-card">
              <div :class="['p-1.5 rounded-md w-fit mb-2', metrics.completionRate >= 0.7 ? 'bg-green-500/10 text-green-600' : 'bg-yellow-500/10 text-yellow-600']">
                <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="22 7 13.5 15.5 8.5 10.5 2 17"/><polyline points="16 7 22 7 22 13"/></svg>
              </div>
              <div class="text-2xl font-bold mb-0.5">{{ Math.round(metrics.completionRate * 100) }}%</div>
              <div class="text-xs text-muted-foreground">完成率 / {{ metrics.completionRate >= 0.7 ? '良好' : '需关注' }}</div>
            </div>
            <div class="p-4 rounded-lg border border-border bg-card">
              <div class="p-1.5 rounded-md w-fit mb-2 bg-blue-500/10 text-blue-600">
                <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
              </div>
              <div class="text-2xl font-bold mb-0.5">{{ metrics.focusMinutes }}</div>
              <div class="text-xs text-muted-foreground">专注时长 / 分钟</div>
            </div>
            <div class="p-4 rounded-lg border border-border bg-card">
              <div class="p-1.5 rounded-md w-fit mb-2 bg-orange-500/10 text-orange-600">
                <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M8.5 14.5A2.5 2.5 0 0 0 11 12c0-1.38-.5-2-1-3-1.072-2.143-.224-4.054 2-6 .5 2.5 2 4.9 4 6.5 2 1.6 3 3.5 3 5.5a7 7 0 1 1-14 0c0-1.153.433-2.294 1-3a2.5 2.5 0 0 0 2.5 2.5z"/></svg>
              </div>
              <div class="text-2xl font-bold mb-0.5">{{ metrics.streakDays }}</div>
              <div class="text-xs text-muted-foreground">连续打卡 / 天</div>
            </div>
          </div>

          <!-- 第二行：阶段 + 周趋势 -->
          <div class="grid grid-cols-2 gap-4">
            <div class="p-4 rounded-lg border border-border bg-card">
              <h3 class="text-sm font-medium mb-3">当前阶段进度</h3>
              <div class="flex items-center justify-between mb-2">
                <span class="text-sm text-muted-foreground truncate">{{ metrics.phaseProgress.name || '无' }}</span>
                <span class="text-sm font-medium">{{ Math.round(metrics.phaseProgress.progress * 100) }}%</span>
              </div>
              <div class="h-2.5 rounded-full bg-muted overflow-hidden mb-2">
                <div class="h-full bg-primary transition-all rounded-full" :style="{ width: metrics.phaseProgress.progress * 100 + '%' }"></div>
              </div>
              <p class="text-xs text-muted-foreground">{{ metrics.phaseProgress.start || '—' }} ~ {{ metrics.phaseProgress.end || '—' }}</p>
            </div>
            <div class="p-4 rounded-lg border border-border bg-card">
              <h3 class="text-sm font-medium mb-3">本周完成率趋势</h3>
              <div class="flex items-end gap-1.5 h-20">
                <div v-for="(day, i) in metrics.weeklyTrend" :key="i" class="flex-1 flex flex-col items-center gap-1">
                  <div class="w-full rounded-sm bg-primary/80 transition-all" :style="{ height: Math.max(day.rate * 100, 2) + '%' }"></div>
                  <span class="text-[10px] text-muted-foreground">{{ (day.date || '').slice(-2) }}</span>
                </div>
              </div>
            </div>
          </div>

          <!-- 第三行：三个图表 -->
          <div class="grid grid-cols-3 gap-4">
            <!-- 精力分配饼图 -->
            <div class="p-4 rounded-lg border border-border bg-card h-[260px] overflow-y-auto">
              <div class="flex items-center gap-2 mb-3">
                <svg class="h-4 w-4 text-muted-foreground" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21.21 15.89A10 10 0 1 1 8 2.83"/><path d="M22 12A10 10 0 0 0 12 2v10z"/></svg>
                <h3 class="text-sm font-medium">精力分配</h3>
              </div>
              <div v-if="metrics.tagsDistribution && metrics.tagsDistribution.length > 0" class="flex flex-col items-center justify-center flex-1">
                <div class="w-[130px] h-[130px] rounded-full flex-shrink-0 mb-3" :style="{ background: pieGradient }"></div>
                <div class="grid grid-cols-2 gap-x-4 gap-y-1">
                  <div v-for="(item, i) in metrics.tagsDistribution" :key="i" class="flex items-center gap-1.5 text-xs">
                    <div class="w-2.5 h-2.5 rounded-sm flex-shrink-0" :style="{ backgroundColor: pieColors[i % pieColors.length] }"></div>
                    <span class="text-muted-foreground truncate max-w-[70px]">{{ item.name }}</span>
                    <span class="font-medium tabular-nums">{{ Math.round((item.value / pieTotal) * 100) }}%</span>
                  </div>
                </div>
              </div>
              <div v-else class="flex items-center justify-center text-xs text-muted-foreground flex-1">暂无数据</div>
            </div>

            <!-- 效率日历（按月切换） -->
            <div class="p-4 rounded-lg border border-border bg-card h-[260px] flex flex-col">
              <div class="flex items-center justify-between mb-3 flex-shrink-0">
                <div class="flex items-center gap-2">
                  <svg class="h-4 w-4 text-muted-foreground" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                  <h3 class="text-sm font-medium">效率日历</h3>
                </div>
                <div class="flex items-center gap-2">
                  <button @click="calMonth--" class="p-1 rounded hover:bg-muted text-muted-foreground"><svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="15 18 9 12 15 6"/></svg></button>
                  <span class="text-xs font-medium w-16 text-center">{{ calYear }}.{{ String(calMonth).padStart(2,'0') }}</span>
                  <button @click="calMonth++" class="p-1 rounded hover:bg-muted text-muted-foreground"><svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 18 15 12 9 6"/></svg></button>
                </div>
              </div>
              <div v-if="calDays.length > 0" class="flex-1 flex flex-col">
                <div class="grid grid-cols-7 gap-0.5 text-[9px] text-center text-muted-foreground mb-1 flex-shrink-0" :style="{ maxWidth: cellSize * 7 + gap * 6 + 'px', margin: '0 auto' }">
                  <span v-for="w in ['一','二','三','四','五','六','日']" :key="w" :style="{ width: cellSize + 'px', textAlign: 'center' }" class="flex-shrink-0">{{ w }}</span>
                </div>
                <div class="grid grid-cols-7 gap-0.5" :style="{ maxWidth: cellSize * 7 + gap * 6 + 'px', margin: '0 auto' }">
                  <div v-for="(day, i) in calDays" :key="i"
                    class="rounded-sm text-[8px] flex items-center justify-center cursor-default"
                    :style="{ width: cellSize + 'px', height: cellSize + 'px' }"
                    :class="day.color"
                    :title="day.label">
                    <span v-if="day.dayNum" class="opacity-60">{{ day.dayNum }}</span>
                  </div>
                </div>
                <div class="flex items-center gap-1.5 mt-2 text-[9px] text-muted-foreground flex-shrink-0">
                  <div class="w-2.5 h-2.5 rounded-sm bg-gray-200 dark:bg-gray-700" title="无数据"></div>
                  <span class="mr-1">无</span>
                  <span class="mr-0.5">低</span>
                  <div class="w-2.5 h-2.5 rounded-sm bg-red-300" title="&lt;30%"></div>
                  <div class="w-2.5 h-2.5 rounded-sm bg-yellow-300" title="30-50%"></div>
                  <div class="w-2.5 h-2.5 rounded-sm bg-green-300" title="50-70%"></div>
                  <div class="w-2.5 h-2.5 rounded-sm bg-green-400" title="70-90%"></div>
                  <div class="w-2.5 h-2.5 rounded-sm bg-green-500" title="≥90%"></div>
                  <span class="ml-0.5">高</span>
                </div>
              </div>
              <div v-else class="flex items-center justify-center h-[100px] text-xs text-muted-foreground">暂无数据</div>
            </div>

            <!-- 甘特图 -->
            <div class="p-4 rounded-lg border border-border bg-card h-[260px] overflow-y-auto">
              <div class="flex items-center gap-2 mb-3">
                <svg class="h-4 w-4 text-muted-foreground" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                <h3 class="text-sm font-medium">阶段进度</h3>
              </div>
              <div v-if="metrics.phases && metrics.phases.length > 0" class="space-y-2.5">
                <div v-for="(phase, i) in metrics.phases" :key="i" class="space-y-1">
                  <div class="flex items-center justify-between text-xs">
                    <span class="font-medium truncate mr-2">{{ phase.name }}</span>
                    <span class="text-muted-foreground flex-shrink-0">{{ Math.round(phase.progress * 100) }}%</span>
                  </div>
                  <div class="h-4 rounded-md bg-muted overflow-hidden flex">
                    <div class="h-full transition-all rounded-l-md" :class="phaseColors[i % phaseColors.length]" :style="{ width: phase.progress * 100 + '%' }"></div>
                  </div>
                </div>
              </div>
              <div v-else class="flex items-center justify-center text-xs text-muted-foreground h-[220px]">暂无规划</div>
            </div>
          </div>
        </div>

        <div v-else class="p-8 text-center text-muted-foreground">
          <svg class="h-8 w-8 mx-auto mb-2 opacity-50" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 22h16a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2H8a2 2 0 0 0-2 2v16a2 2 0 0 1-2 2Zm0 0a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2h2"/></svg>
          <p class="text-sm">{{ isLoggedIn ? "加载中..." : "请先登录以查看数据" }}</p>
        </div>
      </div>

      <!-- Features Grid -->
      <div class="max-w-5xl mx-auto">
        <h2 class="text-lg font-semibold mb-4">功能概览</h2>
        <div class="grid grid-cols-3 gap-4">
          <router-link v-for="f in features" :key="f.href" :to="f.href"
            class="group p-5 rounded-lg border border-border bg-card hover:border-border/80 transition-all">
            <div class="p-2 rounded-md bg-muted w-fit mb-3" v-html="f.iconHtml"></div>
            <h3 class="font-medium mb-1 group-hover:text-primary transition-colors">{{ f.title }}</h3>
            <p class="text-sm text-muted-foreground">{{ f.desc }}</p>
          </router-link>
        </div>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, computed, watch, onMounted } from "vue"
import { useAuthStore } from "@/store/index.js"
import { dashboardApi } from "@/api/index.js"
import AppLayout from "@/components/AppLayout.vue"

const auth = useAuthStore()
const metrics = ref(null)
const isLoggedIn = computed(() => auth.isLoggedIn)
const pieColors = ["hsl(210,80%,55%)", "hsl(160,60%,45%)", "hsl(40,90%,50%)", "hsl(340,70%,55%)", "hsl(280,50%,55%)", "hsl(190,70%,50%)"]
const phaseColors = ["bg-primary", "bg-emerald-500", "bg-amber-500", "bg-rose-400", "bg-violet-400"]

// 效率日历按月切换
const now = new Date()
const calYear = ref(now.getFullYear())
const calMonth = ref(now.getMonth() + 1)
const gap = 2
const cellSize = computed(() => {
  // 板块固定高260px，减去标题/导航/星期头/图例/边距后，剩余高度分给5行
  const panelH = 260, pad = 16, titleH = 36, weekH = 15, legendH = 24
  const avail = panelH - pad * 2 - titleH - weekH - legendH
  const gapTotal = gap * 4 // 5行有4个行间距
  return Math.floor((avail - gapTotal) / 5)
})
watch(calMonth, (m) => {
  if (m > 12) { calMonth.value = 1; calYear.value++ }
  else if (m < 1) { calMonth.value = 12; calYear.value-- }
})
const calDays = computed(() => {
  const data = (metrics.value?.dailyCompletion || []).reduce((map, d) => {
    map[d.date] = d.rate
    return map
  }, {})
  const year = calYear.value
  const month = calMonth.value
  const first = new Date(year, month - 1, 1)
  const last = new Date(year, month, 0)
  const days = []
  // 填充月初空白（周一为第一天）
  let startWeekday = first.getDay() || 7
  for (let i = 1; i < startWeekday; i++) days.push({ color: '', dayNum: null, label: '' })
  // 当月每一天
  for (let d = 1; d <= last.getDate(); d++) {
    const dateStr = `${year}-${String(month).padStart(2,'0')}-${String(d).padStart(2,'0')}`
    const rate = data[dateStr]
    let color = 'bg-gray-100 dark:bg-gray-800'
    let label = dateStr + ': 无数据'
    if (rate !== undefined && rate >= 0) {
      if (rate >= 0.9) { color = 'bg-green-500'; label = dateStr + ': ' + Math.round(rate * 100) + '%' }
      else if (rate >= 0.7) { color = 'bg-green-400'; label = dateStr + ': ' + Math.round(rate * 100) + '%' }
      else if (rate >= 0.5) { color = 'bg-green-300'; label = dateStr + ': ' + Math.round(rate * 100) + '%' }
      else if (rate >= 0.3) { color = 'bg-yellow-300'; label = dateStr + ': ' + Math.round(rate * 100) + '%' }
      else { color = 'bg-red-300'; label = dateStr + ': ' + Math.round(rate * 100) + '%' }
    }
    days.push({ color, dayNum: d, label })
  }
  return days
})

const pieTotal = computed(() => (metrics.value?.tagsDistribution || []).reduce((s, t) => s + t.value, 0))

const pieGradient = computed(() => {
  const items = metrics.value?.tagsDistribution || []
  if (!items.length || pieTotal.value === 0) return ""
  let parts = [], sum = 0
  items.forEach((item, i) => {
    const angle = (item.value / pieTotal.value) * 360
    if (angle > 0) { parts.push(pieColors[i % pieColors.length] + " " + sum + "deg " + (sum + angle) + "deg"); sum += angle }
  })
  return "conic-gradient(" + parts.join(", ") + ")"
})

const features = [
  { href: "/chat", title: "AI 对话", desc: "与规划 Agent 进行自然对话，获得个性化的成长建议",
    iconHtml: '<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>' },
  { href: "/planning", title: "智能规划", desc: "基于目标生成结构化规划，支持动态调整",
    iconHtml: '<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 22h16a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2H8a2 2 0 0 0-2 2v16a2 2 0 0 1-2 2Zm0 0a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2h2"/></svg>' },
  { href: "/timer", title: "番茄钟", desc: "专注计时，自动记录学习数据",
    iconHtml: '<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>' },
  { href: "/todos", title: "待办清单", desc: "与规划联动，自动同步每日任务",
    iconHtml: '<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>' },
  { href: "/calendar", title: "同步日历", desc: "时间块视图，关键节点高亮",
    iconHtml: '<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>' },
  { href: "/agents", title: "定制 Agent", desc: "创建专属助理，与规划 Agent 协同工作",
    iconHtml: '<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>' },
]

onMounted(async () => {
  if (!isLoggedIn.value) return
  try {
    const res = await dashboardApi.getMetrics()
    if (res.data) metrics.value = res.data
  } catch { /* ignore */ }
})
</script>
