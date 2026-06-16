<template>
  <AppLayout>
    <div class="p-6 max-w-2xl mx-auto space-y-6">
      <h1 class="text-xl font-bold">设置</h1>
      <div class="space-y-4">
        <div class="p-4 border border-border rounded-lg bg-card">
          <h2 class="text-sm font-medium mb-3">API 配置</h2>
          <div class="space-y-3">
            <div>
              <label class="text-xs text-muted-foreground">API Key</label>
              <input v-model="apiKey" type="password" placeholder="输入 API Key"
                class="w-full mt-1 px-3 py-2 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring" />
            </div>
            <div>
              <label class="text-xs text-muted-foreground">API 地址（可选）</label>
              <input v-model="apiUrl" placeholder="https://api.example.com/v1/chat/completions"
                class="w-full mt-1 px-3 py-2 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring" />
            </div>
            <div>
              <label class="text-xs text-muted-foreground">模型名（可选）</label>
              <input v-model="model" placeholder="deepseek-chat"
                class="w-full mt-1 px-3 py-2 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring" />
            </div>
            <p v-if="saveMsg" class="text-xs" :class="saveMsgType === 'ok' ? 'text-green-600' : 'text-red-500'">{{ saveMsg }}</p>
            <div class="flex gap-2">
              <button @click="handleSave" :disabled="saving"
                class="px-4 py-1.5 rounded-md bg-primary text-primary-foreground text-xs hover:bg-primary/90 disabled:opacity-50">
                {{ saving ? "保存中..." : "保存" }}
              </button>
              <button v-if="hasKey" @click="handleDelete"
                class="px-4 py-1.5 rounded-md border border-red-200 text-red-600 text-xs hover:bg-red-50">
                删除 Key
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, onMounted } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { settingsApi } from "@/api/index.js"

const apiKey = ref(""); const apiUrl = ref(""); const model = ref("")
const hasKey = ref(false); const saving = ref(false)
const saveMsg = ref(""); const saveMsgType = ref("")

onMounted(async () => {
  try {
    const res = await settingsApi.getApiKey()
    if (res.code === 200 && res.data) {
      hasKey.value = res.data.hasCustomKey || false
      if (res.data.api_url) apiUrl.value = res.data.api_url
      if (res.data.model) model.value = res.data.model
    }
  } catch { /* ignore */ }
})

async function handleSave() {
  saving.value = true; saveMsg.value = ""
  try {
    const res = await settingsApi.saveApiKey(apiKey.value, model.value || undefined, apiUrl.value || undefined)
    if (res.code === 200) { saveMsg.value = "配置已保存"; saveMsgType.value = "ok"; hasKey.value = true }
    else { saveMsg.value = res.message || "保存失败"; saveMsgType.value = "err" }
  } catch { saveMsg.value = "网络错误"; saveMsgType.value = "err" }
  finally { saving.value = false }
}

async function handleDelete() {
  try {
    await settingsApi.deleteApiKey()
    apiKey.value = ""; hasKey.value = false
    saveMsg.value = "已删除"; saveMsgType.value = "ok"
  } catch { /* ignore */ }
}
</script>
