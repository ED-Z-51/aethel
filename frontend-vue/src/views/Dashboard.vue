<template>
  <AppLayout>
    <div class="p-6 max-w-4xl mx-auto space-y-6">
      <h1 class="text-xl font-bold">首页</h1>
      <div v-if="loading" class="text-center text-sm text-muted-foreground py-10">加载中...</div>
      <div v-else-if="metrics" class="space-y-6">
        <!-- 今日任务 -->
        <div class="grid grid-cols-2 sm:grid-cols-4 gap-3">
          <div class="p-4 border border-border rounded-lg bg-card">
            <p class="text-[10px] text-muted-foreground">今日任务</p>
            <p class="text-lg font-bold">{{ metrics.todayTasks?.completed || 0 }}/{{ metrics.todayTasks?.total || 0 }}</p>
          </div>
          <div class="p-4 border border-border rounded-lg bg-card">
            <p class="text-[10px] text-muted-foreground">完成率</p>
            <p class="text-lg font-bold">{{ (metrics.completionRate * 100 || 0).toFixed(0) }}%</p>
          </div>
          <div class="p-4 border border-border rounded-lg bg-card">
            <p class="text-[10px] text-muted-foreground">专注时长</p>
            <p class="text-lg font-bold">{{ metrics.focusMinutes || 0 }}min</p>
          </div>
          <div class="p-4 border border-border rounded-lg bg-card">
            <p class="text-[10px] text-muted-foreground">连续打卡</p>
            <p class="text-lg font-bold">{{ metrics.streakDays || 0 }}天</p>
          </div>
        </div>
        <!-- 阶段进度 -->
        <div v-if="metrics.phaseProgress" class="p-4 border border-border rounded-lg bg-card">
          <h2 class="text-sm font-medium mb-3">阶段进度</h2>
          <div class="space-y-2">
            <div v-for="(p, i) in phaseList" :key="i" class="space-y-1">
              <div class="flex justify-between text-xs">
                <span>{{ p.name }}</span>
                <span class="text-muted-foreground">{{ (p.progress * 100).toFixed(0) }}%</span>
              </div>
              <div class="h-2 bg-muted rounded-full overflow-hidden">
                <div class="h-full rounded-full bg-primary transition-all" :style="{ width: (p.progress * 100) + '%' }"></div>
              </div>
            </div>
          </div>
        </div>
        <!-- 周趋势 -->
        <div v-if="metrics.weeklyTrend?.length" class="p-4 border border-border rounded-lg bg-card">
          <h2 class="text-sm font-medium mb-3">周趋势</h2>
          <div class="flex items-end gap-2 h-24">
            <div v-for="(d, i) in metrics.weeklyTrend" :key="i" class="flex-1 flex flex-col items-center gap-1">
              <div class="w-full bg-primary rounded-t transition-all" :style="{ height: (d.rate * 100) + '%' }"></div>
              <span class="text-[10px] text-muted-foreground">{{ d.date?.slice(5) || "" }}</span>
            </div>
          </div>
        </div>
      </div>
      <p v-else class="text-center text-sm text-muted-foreground py-10">暂无数据</p>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, computed, onMounted } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { dashboardApi } from "@/api/index.js"

const metrics = ref(null); const loading = ref(true)

const phaseList = computed(() => {
  if (!metrics.value?.phaseProgress) return []
  const p = metrics.value.phaseProgress
  if (Array.isArray(p)) return p
  return [p]
})

onMounted(async () => {
  try {
    const res = await dashboardApi.getMetrics()
    if (res.code === 200) metrics.value = res.data
  } catch { /* ignore */ }
  finally { loading.value = false }
})
</script>
