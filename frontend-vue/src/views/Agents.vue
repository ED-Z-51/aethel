<template>
  <AppLayout>
    <div class="p-6 max-w-3xl mx-auto">
      <div class="mb-6">
        <div class="flex items-center gap-2 mb-1">
          <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
          <h1 class="text-xl font-semibold">定制 Agent</h1>
        </div>
        <p class="text-sm text-muted-foreground">创建专属助理，与规划 Agent 协同工作</p>
      </div>
      <div v-if="loading" class="flex justify-center py-16"><svg class="h-8 w-8 animate-spin text-muted-foreground" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg></div>
      <div v-else-if="agents.length === 0" class="text-center py-16 text-muted-foreground">
        <svg class="h-12 w-12 mx-auto mb-4 opacity-30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
        <p class="text-sm mb-4">还没有定制 Agent</p>
        <button @click="showCreate=true" class="px-4 py-2 rounded-md bg-primary text-primary-foreground text-sm">+ 创建 Agent</button>
      </div>
      <div v-else class="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div v-for="agent in agents" :key="agent.agent_id" class="p-5 rounded-lg border border-border bg-card space-y-3 hover:shadow-sm transition-shadow">
          <div class="flex items-start justify-between">
            <div><h3 class="font-medium">{{ agent.name }}</h3><p class="text-xs text-muted-foreground">{{ agent.role || "自定义" }}</p></div>
            <div class="flex gap-1">
              <button @click="editAgent(agent)" class="p-1.5 rounded-md hover:bg-muted"><svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg></button>
              <button @click="deleteAgent(agent)" class="p-1.5 rounded-md hover:bg-red-50"><svg class="h-3.5 w-3.5 text-muted-foreground hover:text-red-500" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 6h18M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg></button>
            </div>
          </div>
          <p v-if="agent.description" class="text-xs text-muted-foreground">{{ agent.description }}</p>
          <div class="flex items-center justify-between">
            <router-link :to="'/agents/'+agent.agent_id" class="text-xs text-primary hover:underline">开始对话</router-link>
            <span class="text-[10px] px-2 py-0.5 rounded-full" :class="agent.linked_to_main_goal ? 'bg-emerald-50 text-emerald-700' : 'bg-muted text-muted-foreground'">{{ agent.linked_to_main_goal ? "已关联" : "未关联" }}</span>
          </div>
        </div>
      </div>
      <button v-if="agents.length > 0" @click="showCreate=true" class="w-full mt-4 py-3 rounded-lg border border-dashed border-border text-sm text-muted-foreground hover:bg-muted transition-colors">+ 创建新 Agent</button>
    </div>
    <!-- create/edit modal -->
    <div v-if="showCreate" class="fixed inset-0 z-50 bg-black/30 flex items-center justify-center" @click.self="showCreate=false">
      <div class="bg-card border border-border rounded-xl p-6 w-full max-w-sm mx-4 space-y-4">
        <h3 class="font-medium">{{ editing ? "编辑 Agent" : "创建 Agent" }}</h3>
        <div><label class="text-xs text-muted-foreground">名称</label><input v-model="form.name" placeholder="如：英语教练" class="w-full mt-1 px-3 py-2 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring" /></div>
        <div><label class="text-xs text-muted-foreground">描述</label><textarea v-model="form.description" rows="2" placeholder="描述这个 Agent 的角色" class="w-full mt-1 px-3 py-2 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring"></textarea></div>
        <div class="flex items-center gap-2"><input v-model="form.linked" type="checkbox" id="link" /><label for="link" class="text-xs text-muted-foreground">关联主目标</label></div>
        <div class="flex gap-2">
          <button @click="handleSave" :disabled="!form.name" class="flex-1 py-2 rounded-md bg-primary text-primary-foreground text-sm disabled:opacity-50">保存</button>
          <button @click="showCreate=false;resetForm()" class="px-4 py-2 rounded-md border border-border text-sm hover:bg-muted">取消</button>
        </div>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, onMounted } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { agentsApi } from "@/api/index.js"

const agents = ref([]); const loading = ref(true); const showCreate = ref(false); const editing = ref(false); const editId = ref("")
const form = ref({name:"",description:"",linked:false})

onMounted(loadAgents)
async function loadAgents() {
  loading.value = true
  try { const res = await agentsApi.list(); if (res.code === 200 && res.data?.agents) agents.value = res.data.agents }
  catch {} finally { loading.value = false }
}
function resetForm() { form.value = {name:"",description:"",linked:false}; editing.value = false; editId.value = "" }
function editAgent(a) { form.value = {name:a.name,description:a.description||"",linked:a.linked_to_main_goal||false}; editing.value = true; editId.value = a.agent_id; showCreate.value = true }
async function handleSave() {
  try { if (editing.value) await agentsApi.update(editId.value, form.value); else await agentsApi.create({name:form.value.name,description:form.value.description||undefined,role:"custom",linked_to_main_goal:form.value.linked}); showCreate.value = false; resetForm(); await loadAgents() } catch {}
}
async function deleteAgent(a) { if(!confirm("确定删除？")) return; try { await agentsApi.delete(a.agent_id); await loadAgents() } catch {} }
</script>
