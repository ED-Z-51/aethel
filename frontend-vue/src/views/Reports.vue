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
        <div class="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-4 gap-4 mb-6">
          <div class="p-4 rounded-lg border border-border bg-card">
            <div class="text-sm text-muted-foreground mb-1">任务完成率</div>
            <div class="text-2xl font-bold mb-1">{{ Math.round((stats.completion_rate ?? 0) * 100) }}%</div>
            <div class="text-xs text-green-600 flex items-center gap-1"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="22 7 13.5 15.5 8.5 10.5 2 17"/><polyline points="16 7 22 7 22 13"/></svg>{{ periodLabel }}</div>
          </div>
          <div class="p-4 rounded-lg border border-border bg-card">
            <div class="text-sm text-muted-foreground mb-1">专注时长</div>
            <div class="text-2xl font-bold mb-1">{{ stats.focus_minutes ?? 0 }}分钟</div>
            <div class="text-xs text-green-600 flex items-center gap-1"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="22 7 13.5 15.5 8.5 10.5 2 17"/><polyline points="16 7 22 7 22 13"/></svg>{{ activeTab === "daily" ? "今日累计" : "本期累计" }}</div>
          </div>
          <div class="p-4 rounded-lg border border-border bg-card">
            <div class="text-sm text-muted-foreground mb-1">{{ activeTab === "daily" ? "连续天数" : "完成任务" }}</div>
            <div class="text-2xl font-bold mb-1">{{ activeTab === "daily" ? `${stats.streak_days ?? 0}天` : `${stats.completed_tasks ?? 0}/${stats.total_tasks ?? 0}` }}</div>
            <div class="text-xs text-green-600 flex items-center gap-1"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="22 7 13.5 15.5 8.5 10.5 2 17"/><polyline points="16 7 22 7 22 13"/></svg>{{ activeTab === "daily" ? "最长连续" : "本期统计" }}</div>
          </div>
          <div class="p-4 rounded-lg border border-border bg-card">
            <div class="text-sm text-muted-foreground mb-1">{{ activeTab === "daily" ? "中断提醒" : "完成率变化" }}</div>
            <div class="text-2xl font-bold mb-1">{{ activeTab === "daily" ? `${interruptionDays(report?.zero_day_warnings)}天` : `${comparison.completion_rate_change ?? 0}%` }}</div>
            <div class="text-xs text-green-600 flex items-center gap-1"><svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="22 7 13.5 15.5 8.5 10.5 2 17"/><polyline points="16 7 22 7 22 13"/></svg>{{ activeTab === "daily" ? "近7天监测" : "较上一周期" }}</div>
          </div>
        </div>
        <div class="mb-4 text-xs text-muted-foreground">{{ reportDateLabel }}</div>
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
        <div v-if="activeTab !== 'daily'" class="mb-6 p-5 rounded-lg border border-border bg-card">
          <div class="flex items-center gap-2 mb-4">
            <svg class="h-5 w-5 text-primary" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
            <h2 class="font-semibold">周期对比</h2>
          </div>
          <div class="grid gap-3 md:grid-cols-3">
            <div class="p-3 rounded-md bg-muted/50">
              <div class="text-xs text-muted-foreground mb-1">完成率变化</div>
              <div class="text-sm font-medium">{{ comparison.completion_rate_change ?? 0 }}%</div>
            </div>
            <div class="p-3 rounded-md bg-muted/50">
              <div class="text-xs text-muted-foreground mb-1">专注时长变化</div>
              <div class="text-sm font-medium">{{ comparison.focus_minutes_change ?? 0 }}%</div>
            </div>
            <div class="p-3 rounded-md bg-muted/50">
              <div class="text-xs text-muted-foreground mb-1">趋势</div>
              <div class="text-sm font-medium">{{ trendText }}</div>
            </div>
          </div>
          <p class="text-sm text-muted-foreground mt-4">{{ comparison.description ?? "暂无周期对比数据" }}</p>
        </div>
        <div v-else class="mb-6 p-5 rounded-lg border border-border bg-card">
          <div class="flex items-center gap-2 mb-4">
            <svg class="h-5 w-5 text-primary" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>
            <h2 class="font-semibold">零封监测</h2>
          </div>
          <div v-if="report?.zero_day_warnings?.length" class="space-y-2">
            <div v-for="(warning, i) in report.zero_day_warnings" :key="i" class="p-3 rounded-md bg-muted/50 text-sm">{{ warning }}</div>
          </div>
          <p v-else class="text-sm text-muted-foreground">近 7 天暂无零封风险</p>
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
        <div v-if="activeTab === 'daily'" class="mb-6">
          <div class="flex items-center justify-between mb-3">
            <h2 class="font-semibold">日报历史</h2>
            <button @click="loadDailyHistory" class="text-xs px-2 py-1 rounded-md border border-border hover:bg-muted transition-colors">刷新</button>
          </div>
          <div v-if="dailyHistoryLoading" class="py-6 text-sm text-muted-foreground">加载中...</div>
          <div v-else-if="dailyHistory.length" class="space-y-4">
            <article v-for="item in dailyHistory" :key="item.report_id" class="p-5 rounded-lg border border-border bg-card">
              <div class="flex items-center justify-between gap-3 mb-4">
                <div>
                  <div class="text-sm font-medium">{{ item.report_date || "未知日期" }}</div>
                  <div class="text-xs text-muted-foreground">{{ item.created_at || "" }}</div>
                </div>
                <span class="text-[11px] px-2 py-0.5 rounded-full bg-green-500/10 text-green-600">{{ item.status || "final" }}</span>
              </div>
              <div class="text-sm leading-6 whitespace-pre-wrap">{{ item.full_report || "暂无完整日报内容" }}</div>
              <div v-if="item.ai_insight" class="mt-4 pt-4 border-t border-border">
                <div class="text-xs font-medium text-muted-foreground mb-1">AI 洞察</div>
                <p class="text-sm leading-6 whitespace-pre-wrap">{{ item.ai_insight }}</p>
              </div>
              <div v-if="item.adjustment_summary" class="mt-4 pt-4 border-t border-border">
                <div class="text-xs font-medium text-muted-foreground mb-1">调整摘要</div>
                <p class="text-sm leading-6 whitespace-pre-wrap">{{ item.adjustment_summary }}</p>
              </div>
            </article>
          </div>
          <p v-else class="text-sm text-muted-foreground">暂无日报历史</p>
        </div>
      </template>
    </div>
  </AppLayout>
</template>

<script setup>
import { computed, ref, watch, onMounted } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { reportsApi } from "@/api/index.js"

const activeTab = ref("daily"); const report = ref(null); const loading = ref(true)
const dailyHistory = ref([]); const dailyHistoryLoading = ref(false)

const stats = computed(() => report.value?.stats ?? report.value?.current_stats ?? {})
const comparison = computed(() => report.value?.comparison ?? {})
const periodLabel = computed(() => ({ daily: "当日", weekly: "本周", monthly: "本月" }[activeTab.value]))
const reportDateLabel = computed(() => {
  if (activeTab.value === "daily") return `报告日期：${report.value?.date ?? "今日"}`
  const current = report.value?.current_period
  if (!current) return "报告周期：本期"
  return `报告周期：${current.start} ~ ${current.end}`
})
const trendText = computed(() => {
  const trend = comparison.value.trend
  return trend === "improving" ? "改善中" : trend === "declining" ? "下降" : "稳定"
})
function interruptionDays(warnings) {
  return Array.isArray(warnings)
    ? Math.max(0, ...warnings.map(w => Number(w.streak_days ?? w.streakDays ?? 0)))
    : 0
}

async function loadReport() {
  loading.value = true
  try {
    const res = activeTab.value === "daily"
      ? await reportsApi.getDaily()
      : await reportsApi.getPeriod(activeTab.value)
    if (res.code === 200 && res.data) report.value = res.data
    if (activeTab.value === "daily") await loadDailyHistory()
  } catch {} finally { loading.value = false }
}
async function loadDailyHistory() {
  dailyHistoryLoading.value = true
  try {
    const res = await reportsApi.getDailyHistory(30)
    dailyHistory.value = res.code === 200 && Array.isArray(res.data)
      ? res.data.map(normalizeDailyHistoryItem)
      : []
  } catch {
    dailyHistory.value = []
  } finally {
    dailyHistoryLoading.value = false
  }
}
function normalizeDailyHistoryItem(item) {
  return {
    ...item,
    report_id: item.report_id || item.reportId,
    report_date: item.report_date || item.reportDate,
    created_at: item.created_at || item.createdAt,
    ai_insight: item.ai_insight || item.aiInsight,
    adjustment_summary: item.adjustment_summary || item.adjustmentSummary,
    full_report: item.full_report || item.fullReport || extractReportFromContent(item.content),
  }
}
function extractReportFromContent(content) {
  if (!content) return ""
  if (typeof content === "object") return content.reply || ""
  try {
    const parsed = JSON.parse(content)
    return parsed?.reply || content
  } catch {
    return content
  }
}
watch(activeTab, loadReport)
onMounted(loadReport)
</script>
