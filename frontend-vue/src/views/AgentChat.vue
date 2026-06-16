<template>
  <AppLayout>
    <div class="h-[calc(100vh-3rem)] flex flex-col">
      <div class="p-4 border-b border-border">
        <router-link to="/agents" class="text-xs text-muted-foreground hover:text-foreground">&larr; 返回 Agent 列表</router-link>
        <h2 class="font-medium mt-1">{{ agentName || "Agent" }}</h2>
      </div>
      <div class="flex-1 overflow-y-auto p-6">
        <div class="max-w-3xl mx-auto space-y-4">
          <div v-if="loading" class="text-center py-10 text-muted-foreground">加载中...</div>
          <template v-else>
            <div v-for="msg in messages" :key="msg.id" class="flex gap-3" :class="msg.role === 'user' ? 'justify-end' : 'justify-start'">
              <div v-if="msg.role === 'assistant'"
                class="flex-shrink-0 w-8 h-8 rounded-full bg-primary/10 flex items-center justify-center mt-[5px]">
                <svg xmlns="http://www.w3.org/2000/svg" class="h-4 w-4 text-primary" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2L2 7l10 5 10-5-10-5zM2 17l10 5 10-5M2 12l10 5 10-5"/></svg>
              </div>
              <div class="max-w-[80%]">
                <div class="px-4 py-3 rounded-lg whitespace-pre-line text-sm" :class="msg.role === 'user' ? 'bg-primary text-primary-foreground' : 'bg-muted'">
                  {{ msg.content }}
                </div>
              </div>
            </div>
          </template>
        </div>
      </div>
      <div class="p-4 border-t border-border">
        <div class="max-w-3xl mx-auto flex gap-2">
          <input v-model="input" @keyup.enter="handleSend" :disabled="sending" placeholder="输入你的问题..."
            class="flex-1 px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring disabled:opacity-50" />
          <button @click="handleSend" :disabled="sending || !input.trim()"
            class="px-4 py-2.5 rounded-md bg-primary text-primary-foreground hover:bg-primary/90 transition-colors disabled:opacity-50">
            <svg xmlns="http://www.w3.org/2000/svg" class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 2L11 13M22 2l-7 20-4-9-9-4 20-7z"/></svg>
          </button>
        </div>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, onMounted } from "vue"
import { useRoute } from "vue-router"
import AppLayout from "@/components/AppLayout.vue"
import { agentsApi } from "@/api/index.js"

const route = useRoute()
const agentId = route.params.agentId
const agentName = ref("")
const messages = ref([])
const input = ref("")
const sending = ref(false)
const loading = ref(true)
const convId = ref(localStorage.getItem("agent_conv_" + agentId) || null)
let nextId = 1

onMounted(async () => {
  // 恢复本地消息
  const saved = localStorage.getItem("agent_msgs_" + agentId)
  if (saved) { try { messages.value = JSON.parse(saved); nextId = messages.value.length + 1 } catch { /* ignore */ } }
  try {
    const res = await agentsApi.getGreeting(agentId)
    if (res.code === 200 && res.data) {
      agentName.value = res.data.agent_name || ""
      if (messages.value.length === 0) {
        messages.value.push({ id: nextId++, role: "assistant", content: res.data.reply })
        saveMessages()
      }
    }
  } catch { /* ignore */ }
  finally { loading.value = false }
})

function saveMessages() { localStorage.setItem("agent_msgs_" + agentId, JSON.stringify(messages.value)) }

async function handleSend() {
  const text = input.value.trim()
  if (!text || sending.value) return
  messages.value.push({ id: nextId++, role: "user", content: text })
  input.value = ""; sending.value = true
  try {
    const res = await agentsApi.chat(agentId, text, convId.value || undefined)
    if (res.code === 200 && res.data) {
      if (res.data.conversation_id) {
        convId.value = res.data.conversation_id
        localStorage.setItem("agent_conv_" + agentId, convId.value)
      }
      messages.value.push({ id: nextId++, role: "assistant", content: res.data.reply })
      saveMessages()
    }
  } catch {
    messages.value.push({ id: nextId++, role: "assistant", content: "网络连接失败，请重试。" })
  }
  finally { sending.value = false; saveMessages() }
}
</script>
