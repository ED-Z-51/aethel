<template>
  <AppLayout>
    <div class="p-6 max-w-3xl mx-auto space-y-6">
      <h1 class="text-xl font-bold">个人中心</h1>
      <div class="flex gap-2 mb-4">
        <button v-for="tab in tabs" :key="tab.key" @click="activeTab = tab.key"
          class="px-3 py-1.5 rounded-md text-xs transition-colors"
          :class="activeTab === tab.key ? 'bg-primary text-primary-foreground' : 'border border-border hover:bg-muted'">
          {{ tab.label }}
        </button>
      </div>
      <!-- Agent 认知 Tab -->
      <div v-if="activeTab === 'cognition'" class="space-y-4">
        <div v-if="profileLoading" class="text-center text-sm text-muted-foreground py-10">加载中...</div>
        <div v-else-if="profile" class="space-y-4">
          <div class="p-4 border border-border rounded-lg bg-card">
            <h2 class="text-sm font-medium mb-3">AI 对你的认知</h2>
            <p class="text-sm text-muted-foreground whitespace-pre-line">{{ profile.summary || "暂无认知数据" }}</p>
          </div>
          <div v-if="profile.tags?.length" class="space-y-2">
            <h2 class="text-sm font-medium">认知标签</h2>
            <div v-for="tag in profile.tags" :key="tag.tag" class="flex items-center justify-between p-3 rounded-md border border-border bg-card">
              <div>
                <span class="text-sm">{{ tag.tag }}</span>
                <span v-if="tag.confidence" class="ml-2 text-[10px] px-1.5 py-0.5 rounded-full"
                  :class="tag.confidence === 'high' ? 'bg-green-50 text-green-700' : tag.confidence === 'medium' ? 'bg-amber-50 text-amber-700' : 'bg-muted text-muted-foreground'">
                  {{ tag.confidence === "high" ? "高置信度" : tag.confidence === "medium" ? "中置信度" : "低置信度" }}
                </span>
              </div>
              <button @click="correctTag(tag)" class="text-[10px] text-primary hover:underline">校正</button>
            </div>
          </div>
          <div class="p-4 border border-border rounded-lg bg-card">
            <h2 class="text-sm font-medium mb-3">信息包</h2>
            <div class="flex gap-2">
              <button @click="exportInfoPackage" class="px-3 py-1.5 rounded-md bg-primary text-primary-foreground text-xs hover:bg-primary/90">导出</button>
              <button @click="showImport = true" class="px-3 py-1.5 rounded-md border border-border text-xs hover:bg-muted">导入</button>
            </div>
            <p v-if="exportData" class="mt-3 text-xs text-muted-foreground whitespace-pre-wrap break-all max-h-40 overflow-y-auto p-2 rounded bg-muted/30">{{ exportData }}</p>
          </div>
        </div>
        <p v-else class="text-center text-sm text-muted-foreground py-10">暂无认知数据</p>
        <!-- 日报历史 -->
        <div class="p-4 border border-border rounded-lg bg-card">
          <h2 class="text-sm font-medium mb-3">日报历史</h2>
          <div v-if="reportsLoading" class="text-xs text-muted-foreground">加载中...</div>
          <div v-else-if="reports.length" class="space-y-2">
            <div v-for="r in reports" :key="r.report_id" class="p-3 rounded-md bg-muted/30 cursor-pointer" @click="selectedReport = r">
              <div class="flex justify-between text-xs">
                <span class="font-medium">{{ r.report_date }}</span>
                <span class="text-muted-foreground">{{ r.status }}</span>
              </div>
              <p class="text-xs text-muted-foreground mt-1 truncate">{{ r.ai_insight || "无摘要" }}</p>
            </div>
          </div>
          <p v-else class="text-xs text-muted-foreground">暂无日报历史</p>
        </div>
      </div>
      <!-- 数据报告 Tab -->
      <div v-if="activeTab === 'reports'" class="space-y-4">
        <p class="text-sm text-muted-foreground">完整报告请查看 <router-link to="/reports" class="text-primary hover:underline">数据报告</router-link> 页面</p>
      </div>
      <!-- 导入弹窗 -->
      <div v-if="showImport" class="fixed inset-0 z-50 bg-black/30 flex items-center justify-center" @click.self="showImport = false">
        <div class="bg-card border border-border rounded-xl p-6 w-full max-w-lg mx-4 space-y-4">
          <h3 class="font-medium">导入信息包</h3>
          <textarea v-model="importText" rows="6" placeholder="粘贴信息包 JSON..."
            class="w-full px-3 py-2 rounded-md border border-input bg-background text-xs focus:outline-none focus:ring-2 focus:ring-ring"></textarea>
          <div class="flex gap-2">
            <button @click="handleImport" :disabled="!importText" class="flex-1 py-2 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 disabled:opacity-50">导入</button>
            <button @click="showImport = false; importText = ''" class="px-4 py-2 rounded-md border border-border text-sm hover:bg-muted">取消</button>
          </div>
        </div>
      </div>
      <!-- 报告详情弹窗 -->
      <div v-if="selectedReport" class="fixed inset-0 z-50 bg-black/30 flex items-center justify-center" @click.self="selectedReport = null">
        <div class="bg-card border border-border rounded-xl p-6 w-full max-w-lg mx-4 space-y-3">
          <div class="flex justify-between">
            <h3 class="font-medium">{{ selectedReport.report_date }} 日报</h3>
            <button @click="selectedReport = null" class="p-1 rounded-md hover:bg-muted">?</button>
          </div>
          <p class="text-sm whitespace-pre-line">{{ selectedReport.ai_insight || "无内容" }}</p>
          <p v-if="selectedReport.adjustment_summary" class="text-xs text-muted-foreground">调整：{{ selectedReport.adjustment_summary }}</p>
        </div>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, onMounted } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { memoryApi, reportsApi } from "@/api/index.js"

const activeTab = ref("cognition")
const tabs = [{ key: "cognition", label: "Agent 认知" }, { key: "reports", label: "数据报告" }]
const profile = ref(null); const profileLoading = ref(true)
const reports = ref([]); const reportsLoading = ref(true)
const exportData = ref(""); const showImport = ref(false); const importText = ref("")
const selectedReport = ref(null)

onMounted(async () => {
  await loadProfile(); await loadReports()
})

async function loadProfile() {
  profileLoading.value = true
  try {
    const res = await memoryApi.getProfile()
    if (res.code === 200) profile.value = res.data
  } catch { /* ignore */ }
  finally { profileLoading.value = false }
}

async function loadReports() {
  reportsLoading.value = true
  try {
    const res = await reportsApi.getDailyHistory(30)
    if (res.code === 200 && Array.isArray(res.data)) reports.value = res.data
  } catch { /* ignore */ }
  finally { reportsLoading.value = false }
}

async function exportInfoPackage() {
  try {
    const res = await memoryApi.getInfoPackage()
    if (res.code === 200) exportData.value = typeof res.data === "string" ? res.data : JSON.stringify(res.data, null, 2)
  } catch { /* ignore */ }
}

async function handleImport() {
  if (!importText.value) return
  try {
    const res = await memoryApi.importInfoPackage(importText.value)
    if (res.code === 200) { showImport.value = false; importText.value = ""; await loadProfile() }
  } catch { /* ignore */ }
}

function correctTag(tag) {
  const correction = prompt("校正标签「" + tag.tag + "」为：", tag.tag)
  if (correction && correction !== tag.tag) {
    memoryApi.correctTag({ tagType: "weakness", tagName: tag.tag, correction })
  }
}
</script>
