<template>
  <AppLayout>
    <div class="p-6 max-w-3xl mx-auto space-y-6">
      <div class="flex items-center justify-between">
        <h1 class="text-xl font-bold">定制 Agent</h1>
        <button @click="showCreate = true" class="px-3 py-1.5 rounded-md bg-primary text-primary-foreground text-xs hover:bg-primary/90">+ 创建</button>
      </div>
      <div v-if="loading" class="text-center text-sm text-muted-foreground py-10">加载中...</div>
      <div v-else-if="agents.length" class="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div v-for="agent in agents" :key="agent.agent_id" class="border border-border rounded-lg bg-card p-4 space-y-3 hover:shadow-sm transition-shadow">
          <div class="flex items-start justify-between">
            <div>
              <h3 class="font-medium">{{ agent.name }}</h3>
              <p class="text-xs text-muted-foreground">{{ agent.role || "自定义" }}</p>
            </div>
            <div class="flex gap-1">
              <button @click="editAgent(agent)" class="p-1.5 rounded-md hover:bg-muted transition-colors">
                <svg xmlns="http://www.w3.org/2000/svg" class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
              </button>
              <button @click="deleteAgent(agent)" class="p-1.5 rounded-md hover:bg-red-50 transition-colors">
                <svg xmlns="http://www.w3.org/2000/svg" class="h-3.5 w-3.5 text-muted-foreground hover:text-red-500" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 6h18M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
              </button>
            </div>
          </div>
          <p v-if="agent.description" class="text-xs text-muted-foreground">{{ agent.description }}</p>
          <div class="flex items-center justify-between">
            <router-link :to="'/agents/' + agent.agent_id" class="text-xs text-primary hover:underline">开始对话</router-link>
            <span class="text-[10px] px-2 py-0.5 rounded-full" :class="agent.linked_to_main_goal ? 'bg-emerald-50 text-emerald-700' : 'bg-muted text-muted-foreground'">
              {{ agent.linked_to_main_goal ? "已关联" : "未关联" }}
            </span>
          </div>
        </div>
      </div>
      <p v-else class="text-center text-sm text-muted-foreground py-10">还没有定制 Agent</p>
      <!-- 创建弹窗 -->
      <div v-if="showCreate" class="fixed inset-0 z-50 bg-black/30 flex items-center justify-center" @click.self="showCreate = false">
        <div class="bg-card border border-border rounded-xl p-6 w-full max-w-sm mx-4 space-y-4">
          <h3 class="font-medium">{{ editing ? "编辑 Agent" : "创建 Agent" }}</h3>
          <div>
            <label class="text-xs text-muted-foreground">名称</label>
            <input v-model="form.name" placeholder="如：英语教练"
              class="w-full mt-1 px-3 py-2 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring" />
          </div>
          <div>
            <label class="text-xs text-muted-foreground">角色描述</label>
            <textarea v-model="form.description" rows="2" placeholder="描述这个 Agent 的角色和行为方式"
              class="w-full mt-1 px-3 py-2 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring"></textarea>
          </div>
          <div class="flex items-center gap-2">
            <input v-model="form.linked" type="checkbox" id="link-toggle" />
            <label for="link-toggle" class="text-xs text-muted-foreground">关联主目标（报告会同步到规划 Agent）</label>
          </div>
          <div class="flex gap-2">
            <button @click="handleSave" :disabled="!form.name"
              class="flex-1 py-2 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 disabled:opacity-50">
              保存
            </button>
            <button @click="showCreate = false; resetForm()" class="px-4 py-2 rounded-md border border-border text-sm hover:bg-muted">取消</button>
          </div>
        </div>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, onMounted } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { agentsApi } from "@/api/index.js"

const agents = ref([]); const loading = ref(true)
const showCreate = ref(false); const editing = ref(false); const editId = ref("")
const form = ref({ name: "", description: "", linked: false })

onMounted(loadAgents)
async function loadAgents() {
  loading.value = true
  try { const res = await agentsApi.list(); if (res.code === 200 && res.data?.agents) agents.value = res.data.agents }
  catch { /* ignore */ }
  finally { loading.value = false }
}

function resetForm() { form.value = { name: "", description: "", linked: false }; editing.value = false; editId.value = "" }

function editAgent(agent) {
  form.value = { name: agent.name, description: agent.description || "", linked: agent.linked_to_main_goal || false }
  editing.value = true; editId.value = agent.agent_id; showCreate.value = true
}

async function handleSave() {
  try {
    if (editing.value) await agentsApi.update(editId.value, form.value)
    else await agentsApi.create({ name: form.value.name, description: form.value.description || undefined, role: "custom", linked_to_main_goal: form.value.linked })
    showCreate.value = false; resetForm(); await loadAgents()
  } catch { /* ignore */ }
}

async function deleteAgent(agent) {
  if (!confirm("确定删除 " + agent.name + "？")) return
  try { await agentsApi.delete(agent.agent_id); await loadAgents() } catch { /* ignore */ }
}
</script>
