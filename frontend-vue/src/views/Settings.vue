<template>
  <AppLayout>
    <div class="p-6">
      <!-- Header -->
      <div class="mb-6">
        <div class="flex items-center gap-2 mb-1">
          <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M12 1v2M12 21v2M4.22 4.22l1.42 1.42M18.36 18.36l1.42 1.42M1 12h2M21 12h2M4.22 19.78l1.42-1.42M18.36 5.64l1.42-1.42"/></svg>
          <h1 class="text-xl font-semibold">设置</h1>
        </div>
        <p class="text-sm text-muted-foreground">个性化你的 Aethel 体验</p>
      </div>

      <!-- Theme Section -->
      <div class="mb-6 p-5 rounded-lg border border-border bg-card">
        <h2 class="font-medium mb-3">外观</h2>
        <div class="flex items-center justify-between">
          <div>
            <p class="text-sm font-medium">主题模式</p>
            <p class="text-xs text-muted-foreground mt-1">{{ theme === "light" ? "浅色模式" : "深色模式" }}</p>
          </div>
          <button @click="themeStore.toggleTheme()" class="p-2 rounded-md hover:bg-muted transition-colors">
            <svg v-if="theme === 'light'" class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z"/></svg>
            <svg v-else class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M6.34 17.66l-1.41 1.41M19.07 4.93l-1.41 1.41"/></svg>
          </button>
        </div>
      </div>

      <!-- API Settings -->
      <div class="mb-6 p-5 rounded-lg border border-border bg-card">
        <div class="flex items-center gap-2 mb-4">
          <svg class="h-5 w-5 text-muted-foreground" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 2l-2 2m-7.61 7.61a5.5 5.5 0 1 1-7.778 7.778 5.5 5.5 0 0 1 7.777-7.777zm0 0L15.5 7.5m0 0l3 3L22 7l-3-3m-3.5 3.5L19 4"/></svg>
          <h2 class="font-medium">API 设置</h2>
        </div>

        <div v-if="loading" class="flex items-center gap-2 text-sm text-muted-foreground">
          <svg class="h-4 w-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32" stroke-linecap="round"/></svg>
          加载中...
        </div>
        <div v-else class="space-y-4">
          <div class="flex items-center gap-2 text-sm">
            <span class="text-muted-foreground">当前：</span>
            <span v-if="hasCustomKey" class="flex items-center gap-1 text-green-600">
              <svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
              使用自定义配置
            </span>
            <span v-else class="text-foreground">codingplan 代理（默认）</span>
          </div>

          <div>
            <label class="block text-sm font-medium mb-1.5">API Key</label>
            <input v-model="apiKey" type="password" :placeholder="hasCustomKey ? '输入新 Key 以更新' : 'sk-...'"
              class="block w-full rounded-lg border border-border bg-muted/30 px-3 py-2 text-sm outline-none focus:border-primary focus:ring-1 focus:ring-primary" />
          </div>
          <div>
            <label class="block text-sm font-medium mb-1.5">API 地址 <span class="text-muted-foreground font-normal">（可选，切换第三方 API 时修改）</span></label>
            <input v-model="apiUrl" placeholder="https://token.sensenova.cn/v1/chat/completions"
              class="block w-full rounded-lg border border-border bg-muted/30 px-3 py-2 text-sm outline-none focus:border-primary focus:ring-1 focus:ring-primary" />
          </div>
          <div>
            <label class="block text-sm font-medium mb-1.5">模型名 <span class="text-muted-foreground font-normal">（可选，切换第三方 API 时修改）</span></label>
            <input v-model="model" placeholder="deepseek-v4-flash"
              class="block w-full rounded-lg border border-border bg-muted/30 px-3 py-2 text-sm outline-none focus:border-primary focus:ring-1 focus:ring-primary" />
          </div>

          <div v-if="message"
            class="text-sm px-3 py-2 rounded-md"
            :class="message.type === 'success' ? 'bg-green-500/10 text-green-600' : 'bg-red-500/10 text-red-600'">
            {{ message.text }}
          </div>

          <div class="flex gap-2">
            <button @click="handleSave" :disabled="saving || !apiKey.trim()"
              class="px-4 py-2 rounded-lg bg-primary text-primary-foreground text-sm font-medium hover:bg-primary/90 disabled:opacity-50 transition-colors">
              {{ saving ? "保存中..." : "保存" }}
            </button>
            <button v-if="hasCustomKey" @click="handleDelete" :disabled="saving"
              class="px-4 py-2 rounded-lg border border-border text-sm text-muted-foreground hover:bg-muted transition-colors">
              恢复默认
            </button>
          </div>
          <p class="text-xs text-muted-foreground">未设置时使用服务端默认 codingplan 代理配置。自定义后所有 AI 对话将使用你的配置。</p>
        </div>
      </div>

      <!-- Settings Sections -->
      <div class="grid grid-cols-2 gap-4">
        <div v-for="(section, i) in settingsSections" :key="i" class="p-5 rounded-lg border border-border bg-card">
          <div class="flex items-center gap-2 mb-4" v-html="section.iconHtml"></div>
          <div class="space-y-3">
            <button v-for="(item, j) in section.items" :key="j"
              class="w-full text-left p-3 rounded-md border border-border hover:bg-muted/50 transition-colors">
              <p class="text-sm font-medium">{{ item.label }}</p>
              <p class="text-xs text-muted-foreground mt-0.5">{{ item.desc }}</p>
            </button>
          </div>
        </div>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, onMounted } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { useThemeStore } from "@/store/index.js"
import { settingsApi } from "@/api/index.js"

const themeStore = useThemeStore()
const theme = themeStore.theme
const hasCustomKey = ref(false); const apiKey = ref(""); const apiUrl = ref(""); const model = ref("")
const loading = ref(true); const saving = ref(false); const message = ref(null)

const settingsSections = [
  { iconHtml: '<svg class="h-5 w-5 text-muted-foreground" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg><h2 class="font-medium">账户设置</h2>',
    items: [{ label: "个人信息", desc: "编辑姓名、邮箱等" }, { label: "密码修改", desc: "更新登录密码" }] },
  { iconHtml: '<svg class="h-5 w-5 text-muted-foreground" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9"/><path d="M10.3 21a1.94 1.94 0 0 0 3.4 0"/></svg><h2 class="font-medium">通知设置</h2>',
    items: [{ label: "消息通知", desc: "接收 AI 建议提醒" }, { label: "关键节点提醒", desc: "重要时间点通知" }] },
  { iconHtml: '<svg class="h-5 w-5 text-muted-foreground" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><ellipse cx="12" cy="5" rx="9" ry="3"/><path d="M21 12c0 1.66-4 3-9 3s-9-1.34-9-3"/><path d="M3 5v14c0 1.66 4 3 9 3s9-1.34 9-3V5"/></svg><h2 class="font-medium">数据管理</h2>',
    items: [{ label: "数据导出", desc: "导出所有数据" }, { label: "存储空间", desc: "查看使用情况" }] },
  { iconHtml: '<svg class="h-5 w-5 text-muted-foreground" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg><h2 class="font-medium">帮助与支持</h2>',
    items: [{ label: "使用指南", desc: "产品使用教程" }, { label: "常见问题", desc: "FAQ 解答" }] },
]

onMounted(loadApiKey)
async function loadApiKey() {
  try {
    const res = await settingsApi.getApiKey()
    if (res.code === 200 && res.data) {
      hasCustomKey.value = res.data.hasCustomKey; apiUrl.value = res.data.api_url || ""; model.value = res.data.model || ""
    }
  } catch { /* ignore */ }
  finally { loading.value = false }
}
async function handleSave() {
  if (!apiKey.value.trim()) return; saving.value = true; message.value = null
  try {
    const res = await settingsApi.saveApiKey(apiKey.value.trim(), model.value.trim() || undefined, apiUrl.value.trim() || undefined)
    if (res.code === 200) { hasCustomKey.value = true; message.value = { type: "success", text: "API Key 已保存，AI 对话将使用你的密钥" }; apiKey.value = "" }
    else message.value = { type: "error", text: res.message || "保存失败" }
  } catch { message.value = { type: "error", text: "保存失败，请检查网络" } }
  finally { saving.value = false }
}
async function handleDelete() {
  saving.value = true; message.value = null
  try { await settingsApi.deleteApiKey(); hasCustomKey.value = false; apiKey.value = ""; apiUrl.value = ""; message.value = { type: "success", text: "已恢复默认 DeepSeek 配置" } }
  catch { message.value = { type: "error", text: "删除失败" } }
  finally { saving.value = false } }
</script>
