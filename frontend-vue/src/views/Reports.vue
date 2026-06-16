<template>
  <AppLayout>
    <div class="p-6">
      <div class="mb-6"><h1 class="text-xl font-semibold mb-1">数据报告</h1><p class="text-sm text-muted-foreground">日/周/月洞察与分析</p></div>
      <div class="flex gap-1 mb-6 p-1 rounded-lg bg-muted w-fit">
        <button v-for="t in ['daily','weekly','monthly']" :key="t" @click="activeTab=t"
          :class="['px-4 py-1.5 rounded-md text-sm transition-colors', activeTab === t ? 'bg-background shadow-sm font-medium' : 'text-muted-foreground hover:text-foreground']">
          {{ {daily:"日报",weekly:"周报",monthly:"月报"}[t] }}</button>
      </div>
      <div v-if="loading" class="flex justify-center py-16"><svg class="h-8 w-8 animate-spin text-muted-foreground" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg></div>
      <template v-else>
        <div class="grid grid-cols-4 gap-4 mb-6">
          <div class="p-4 rounded-lg border border-border bg-card">
            <div class="text-sm text-muted-foreground mb-1">任务完成率</div>
            <div class="text-2xl font-bold mb-1">{{ Math.round((report?.stats?.completion_rate ?? 0) * 100) }}%</div>
            <div class="text-xs text-green-600 flex items-center gap-1"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="22 7 13.5 15.5 8.5 10.5 2 17"/><polyline points="16 7 22 7 22 13"/></svg>当日</div>
          </div>
          <div class="p-4 rounded-lg border border-border bg-card">
            <div class="text-sm text-muted-foreground mb-1">专注时长</div>
            <div class="text-2xl font-bold mb-1">{{ report?.stats?.focus_minutes ?? 0 }}分钟</div>
            <div class="text-xs text-green-600 flex items-center gap-1"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="22 7 13.5 15.5 8.5 10.5 2 17"/><polyline points="16 7 22 7 22 13"/></svg>今日累计</div>
          </div>
          <div class="p-4 rounded-lg border border-border bg-card">
            <div class="text-sm text-muted-foreground mb-1">连续天数</div>
            <div class="text-2xl font-bold mb-1">{{ report?.stats?.streak_days ?? 0 }}天</div>
            <div class="text-xs text-green-600 flex items-center gap-1"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="22 7 13.5 15.5 8.5 10.5 2 17"/><polyline points="16 7 22 7 22 13"/></svg>最长连续</div>
          </div>
          <div class="p-4 rounded-lg border border-border bg-card">
            <div class="text-sm text-muted-foreground mb-1">建议采纳率</div>
            <div class="text-2xl font-bold mb-1">{{ Math.round((report?.stats?.adoption_rate ?? 0) * 100) }}%</div>
            <div class="text-xs text-green-600 flex items-center gap-1"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="22 7 13.5 15.5 8.5 10.5 2 17"/><polyline points="16 7 22 7 22 13"/></svg>总体</div>
          </div>
        </div>
        <div class="mb-4 text-xs text-muted-foreground">报告日期：{{ report?.date ?? "今日" }}</div>
        <!-- AI Insights -->
        <div class="mb-6 p-5 rounded-lg border border-border bg-card">
          <div class="flex items-center gap-2 mb-4">
            <svg class="h-5 w-5 text-primary" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M16 7a4 4 0 0 0-8 0v4a4 4 0 0 0 8 0V7z"/><path d="M12 17v3"/></svg>
            <h2 class="font-semibold">AI 洞察</h2>
          </div>
          <div class="space-y-3">
            <div v-for="(s,i) in report?.ai_insights?.strengths" :key="'s'+i" class="flex items-start gap-3">
              <div class="p-1.5 rounded-md bg-green-500/10 text-green-600 mt-0.5"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="22 7 13.5 15.5 8.5 10.5 2 17"/><polyline points="16 7 22 7 22 13"/></svg></div>
              <div><p class="text-sm font-medium">{{ s.title }}</p><p class="text-sm text-muted-foreground">{{ s.description }}</p></div>
            </div>
            <div v-for="(r,i) in report?.ai_insights?.risks" :key="'r'+i" class="flex items-start gap-3">
              <div class="p-1.5 rounded-md bg-yellow-500/10 text-yellow-600 mt-0.5"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg></div>
              <div><p class="text-sm font-medium">{{ r.title }}</p><p class="text-sm text-muted-foreground">{{ r.description }}</p></div>
            </div>
          </div>
        </div>
        <!-- Adjustment Patterns -->
        <div class="mb-6 p-5 rounded-lg border border-border bg-card">
          <div class="flex items-center gap-2 mb-4">
            <svg class="h-5 w-5 text-primary" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
            <h2 class="font-semibold">调整模式分析</h2>
          </div>
          <div v-if="report?.adjustment_patterns?.length">
            <p class="text-sm text-muted-foreground mb-4">共 {{ report.adjustment_patterns.reduce((s,p) => s + p.count, 0) }} 次调整</p>
            <div class="space-y-2">
              <div v-for="(p, i) in report.adjustment_patterns" :key="i" class="flex items-center justify-between p-3 rounded-md bg-muted/50">
                <div class="flex items-center gap-3">
                  <div class="p-1.5 rounded-md bg-primary/10 text-primary"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 18h6"/><path d="M10 22h4"/><path d="M15.09 14c.18-.98.65-1.74 1.41-2.5A4.65 4.65 0 0 0 18 8 6 6 0 0 0 6 8c0 1 .23 2.23 1.5 3.5A4.61 4.61 0 0 1 8.91 14"/></svg></div>
                  <div><p class="text-sm font-medium">{{ p.tag }}</p><p class="text-xs text-muted-foreground">{{ p.description }}</p></div>
                </div>
                <div class="flex items-center gap-2"><span class="text-sm font-medium">{{ p.count }}次</span><span class="text-xs text-muted-foreground">{{ p.trend === "up" ? "↑ 增加" : p.trend === "down" ? "↓ 减少" : "→ 持平" }}</span></div>
              </div>
            </div>
          </div>
          <p v-else class="text-sm text-muted-foreground">暂无调整记录</p>
        </div>
        <!-- AI Suggestions -->
        <div class="mb-6 p-5 rounded-lg border border-primary/20 bg-primary/5">
          <div class="flex items-center gap-2 mb-3">
            <svg class="h-5 w-5 text-primary" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9.937 15.5A2 2 0 0 0 8.5 14.063l-6.135-1.582a.5.5 0 0 1 0-.962L8.5 9.936A2 2 0 0 0 9.937 8.5l1.582-6.135a.5.5 0 0 1 .963 0L14.063 8.5A2 2 0 0 0 15.5 9.937l6.135 1.581a.5.5 0 0 1 0 .964L15.5 14.063A2 2 0 0 0 14.063 15.5l-1.582 6.135a.5.5 0 0 1-.963 0z"/></svg>
            <h2 class="font-semibold">AI 建议</h2>
          </div>
          <div v-if="report?.suggestions?.length" class="space-y-2">
            <div v-for="(s, i) in report.suggestions" :key="i" class="flex items-start gap-2 p-2">
              <div class="p-1 rounded bg-primary/10 text-primary mt-0.5"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg></div>
              <p class="text-sm">{{ s }}</p>
            </div>
          </div>
          <p v-else class="text-sm text-muted-foreground">暂无建议</p>
        </div>
      </template>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, watch, onMounted } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { reportsApi } from "@/api/index.js"

const activeTab = ref("daily"); const report = ref(null); const loading = ref(true)

async function loadReport() {
  loading.value = true
  try {
    const res = await reportsApi.getDaily()
    if (res.code === 200 && res.data) report.value = res.data
  } catch {} finally { loading.value = false }
}
watch(activeTab, loadReport)
onMounted(loadReport)
</script>
