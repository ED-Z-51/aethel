<template>
  <AppLayout>
    <div class="p-6 max-w-3xl mx-auto space-y-6">
      <h1 class="text-xl font-bold">数据报告</h1>
      <div class="flex gap-2 mb-4">
        <button v-for="tab in tabs" :key="tab.key" @click="activeTab = tab.key"
          class="px-3 py-1.5 rounded-md text-xs transition-colors"
          :class="activeTab === tab.key ? 'bg-primary text-primary-foreground' : 'border border-border hover:bg-muted'">
          {{ tab.label }}
        </button>
      </div>
      <div v-if="loading" class="text-center text-sm text-muted-foreground py-10">加载中...</div>
      <div v-else-if="dailyData" class="space-y-4">
        <div class="p-4 border border-border rounded-lg bg-card">
          <h2 class="text-sm font-medium mb-3">{{ activeTab === "daily" ? "今日概览" : activeTab === "weekly" ? "本周概览" : "本月概览" }}</h2>
          <div class="grid grid-cols-2 sm:grid-cols-4 gap-3">
            <div class="p-3 rounded-md bg-background border border-border">
              <p class="text-[10px] text-muted-foreground">完成率</p>
              <p class="text-lg font-bold">{{ (dailyData.stats?.completion_rate * 100 || 0).toFixed(0) }}%</p>
            </div>
            <div class="p-3 rounded-md bg-background border border-border">
              <p class="text-[10px] text-muted-foreground">专注时长</p>
              <p class="text-lg font-bold">{{ dailyData.stats?.focus_minutes || 0 }}min</p>
            </div>
            <div class="p-3 rounded-md bg-background border border-border">
              <p class="text-[10px] text-muted-foreground">连续打卡</p>
              <p class="text-lg font-bold">{{ dailyData.stats?.streak_days || 0 }}天</p>
            </div>
            <div class="p-3 rounded-md bg-background border border-border">
              <p class="text-[10px] text-muted-foreground">采纳率</p>
              <p class="text-lg font-bold">{{ (dailyData.stats?.adoption_rate * 100 || 0).toFixed(0) }}%</p>
            </div>
          </div>
        </div>
        <div v-if="dailyData.ai_insights" class="p-4 border border-border rounded-lg bg-card">
          <h2 class="text-sm font-medium mb-2">AI 洞察</h2>
          <p class="text-sm text-muted-foreground whitespace-pre-line">{{ dailyData.ai_insights.summary || "暂无 AI 洞察" }}</p>
          <div v-if="dailyData.ai_insights.suggestions?.length" class="mt-2">
            <p class="text-xs font-medium text-muted-foreground">建议：</p>
            <ul class="list-disc list-inside text-xs text-muted-foreground mt-1 space-y-0.5">
              <li v-for="(s, i) in dailyData.ai_insights.suggestions" :key="i">{{ s }}</li>
            </ul>
          </div>
        </div>
        <div v-if="dailyData.zero_day_warnings?.length" class="p-4 border border-amber-200 rounded-lg bg-amber-50">
          <p class="text-xs font-medium text-amber-800">?? 零封警告</p>
          <p v-for="(w, i) in dailyData.zero_day_warnings" :key="i" class="text-xs text-amber-700 mt-1">
            {{ w.date }}: {{ w.reason || "无记录" }}
          </p>
        </div>
      </div>
      <p v-else class="text-center text-sm text-muted-foreground py-10">暂无数据</p>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, watch, onMounted } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { reportsApi } from "@/api/index.js"

const activeTab = ref("daily")
const dailyData = ref(null)
const loading = ref(false)
const tabs = [{ key: "daily", label: "日报" }, { key: "weekly", label: "周报" }, { key: "monthly", label: "月报" }]

async function loadData() {
  loading.value = true
  try {
    const date = activeTab.value === "daily" ? "" : "?period=" + activeTab.value
    const res = await reportsApi.getDaily(date)
    if (res.code === 200) dailyData.value = res.data
    else dailyData.value = null
  } catch { dailyData.value = null }
  finally { loading.value = false }
}

watch(activeTab, loadData)
onMounted(loadData)
</script>
