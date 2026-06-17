<template>
  <AppLayout>
    <div class="p-6">
      <div class="mb-6">
        <div class="flex items-center gap-2 mb-1"><svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg><h1 class="text-xl font-semibold">定制 Agent</h1></div>
        <p class="text-sm text-muted-foreground mt-1">创建专属助理，与规划 Agent 协同工作</p>
      </div>
      <div v-if="loading" class="flex items-center justify-center py-12"><svg class="h-6 w-6 animate-spin text-muted-foreground" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg></div>
      <template v-else>
        <!-- My Agents -->
        <div class="mb-8">
          <h2 class="text-sm font-medium mb-3">我的 Agent</h2>
          <div v-if="myAgents.length===0" class="p-8 text-center text-sm text-muted-foreground border border-border rounded-lg">还没有创建 Agent，选择一个模板开始吧</div>
          <div v-else class="grid grid-cols-3 gap-4">
            <div v-for="agent in myAgents" :key="agent.agent_id" class="p-4 rounded-lg border border-border bg-card hover:border-primary/30 transition-colors relative group">
              <div class="flex items-start justify-between mb-2">
                <div class="p-2 rounded-md bg-muted" v-html="roleIcon(agent.role)"></div>
                <div class="flex items-center gap-1">
                  <button @click="editingAgent=agent" class="opacity-0 group-hover:opacity-100 p-1 rounded-md hover:bg-muted text-muted-foreground hover:text-foreground transition-all"><svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg></button>
                  <button @click="deletingAgent=agent" class="opacity-0 group-hover:opacity-100 p-1 rounded-md hover:bg-red-50 text-muted-foreground hover:text-red-600 transition-all"><svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 6h18"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg></button>
                </div>
              </div>
              <h3 class="font-medium mb-1">{{ agent.name }}</h3>
              <p class="text-xs text-muted-foreground mb-1">{{ agent.role }}</p>
              <p v-if="agent.description" class="text-[10px] text-muted-foreground/60 mb-2 line-clamp-2">{{ agent.description }}</p>
              <div class="flex items-center gap-2">
                <router-link :to="'/agents/'+agent.agent_id" class="flex items-center gap-1 text-xs text-primary hover:text-primary/80">
                  <svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>对话
                </router-link>
                <span class="text-muted-foreground/30">|</span>
                <button v-if="agent.linked_to_main_goal" @click="handleGenerateReport(agent.agent_id)" :disabled="generating===agent.agent_id" class="flex items-center gap-1 text-xs text-primary hover:text-primary/80 disabled:opacity-50">
                  <svg v-if="generating===agent.agent_id" class="h-3 w-3 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg>
                  <svg v-else class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>生成能力报告
                </button>
              </div>
            </div>
          </div>
        </div>
        <!-- Templates -->
        <div>
          <h2 class="text-sm font-medium mb-3">创建模板</h2>
          <div class="grid grid-cols-3 gap-4">
            <div v-for="(t,i) in templates" :key="i" @click="creatingRole=t.title" class="p-5 rounded-lg border border-border bg-card hover:border-primary/50 hover:bg-primary/5 transition-colors cursor-pointer">
              <div class="p-2 rounded-md w-fit mb-3" :class="t.color" v-html="t.iconHtml"></div>
              <h3 class="font-medium mb-1">{{ t.title }}</h3>
              <p class="text-sm text-muted-foreground">{{ t.desc }}</p>
            </div>
          </div>
        </div>
      </template>
    </div>

    <!-- Create Modal -->
    <div v-if="creatingRole" class="fixed inset-0 z-50 bg-black/50 flex items-center justify-center" @click="creatingRole=null">
      <div class="bg-background rounded-xl border border-border shadow-xl w-full max-w-md mx-4 overflow-hidden" @click.stop>
        <div class="flex items-center justify-between p-4 border-b border-border">
          <div class="flex items-center gap-2">
            <div class="p-1.5 rounded-md" :class="roleColor(creatingRole)" v-html="roleIcon(creatingRole)"></div>
            <span class="font-medium">创建 {{ creatingRole }}</span>
          </div>
          <button @click="creatingRole=null" class="p-1 rounded-md hover:bg-muted text-muted-foreground"><svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18M6 6l12 12"/></svg></button>
        </div>
        <div class="p-4 space-y-4">
          <div><label class="text-sm font-medium mb-1.5 block">Agent 名称 <span class="text-destructive">*</span></label>
            <input v-model="newName" :placeholder="creatingRole==='自定义'?'给自定义 Agent 起个名字...':'给我的 '+creatingRole+' 起个名字...'" autofocus class="w-full px-3 py-2 rounded-lg border border-border bg-background text-sm focus:outline-none focus:ring-1 focus:ring-primary placeholder:text-muted-foreground" /></div>
          <div><label class="text-sm font-medium mb-1.5 block">描述（可选）</label>
            <textarea v-model="newDesc" :placeholder="creatingRole==='自定义'?'输入这个 Agent 的完整角色定义和行为方式...':'描述这个 '+creatingRole+' 的专长和定位...'" rows="3" class="w-full px-3 py-2 rounded-lg border border-border bg-background text-sm focus:outline-none focus:ring-1 focus:ring-primary resize-none placeholder:text-muted-foreground"></textarea></div>
          <div class="flex items-center justify-between p-3 rounded-lg border border-border bg-card">
            <div class="flex items-center gap-2">
              <span class="text-sm">关联主目标</span>
              <div class="relative" @mouseenter="showTip=true" @mouseleave="showTip=false">
                <svg class="h-3.5 w-3.5 text-muted-foreground cursor-help" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>
                <div v-if="showTip" class="absolute bottom-full mb-2 w-64 p-2.5 rounded-lg bg-popover border border-border shadow-lg text-xs text-popover-foreground z-10" style="left:20px">开启后，此 Agent 会基于与你的对话评估你的能力状况，生成结构化能力简报，并同步到规划 Agent，协助调整整体学习策略。<div class="absolute top-full left-6 border-4 border-transparent border-t-popover"></div></div>
              </div>
            </div>
            <button @click="newLinked=!newLinked" :class="['relative w-10 h-5 rounded-full transition-colors', newLinked ? 'bg-emerald-500' : 'bg-input']">
              <span :class="['absolute top-0.5 w-4 h-4 rounded-full bg-background border border-border shadow-sm transition-all', newLinked ? 'left-[22px]' : 'left-0.5']"></span>
            </button>
          </div>
          <p v-if="createError" class="text-xs text-destructive">{{ createError }}</p>
        </div>
        <div class="flex items-center justify-end gap-2 p-4 border-t border-border">
          <button @click="creatingRole=null" class="px-4 py-2 rounded-lg text-sm text-muted-foreground hover:bg-muted">取消</button>
          <button @click="handleCreate" :disabled="creating||!newName.trim()" class="flex items-center gap-1.5 px-4 py-2 rounded-lg bg-primary text-primary-foreground text-sm hover:bg-primary/90 disabled:opacity-50">
            <svg v-if="creating" class="h-4 w-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg>创建 Agent
          </button>
        </div>
      </div>
    </div>

    <!-- Edit Modal -->
    <div v-if="editingAgent" class="fixed inset-0 z-50 bg-black/50 flex items-center justify-center" @click="editingAgent=null">
      <div class="bg-background rounded-xl border border-border shadow-xl w-full max-w-md mx-4 overflow-hidden" @click.stop>
        <div class="flex items-center justify-between p-4 border-b border-border">
          <div class="flex items-center gap-2">
            <div class="p-1.5 rounded-md" :class="roleColor(editingAgent.role)" v-html="roleIcon(editingAgent.role)"></div>
            <span class="font-medium">编辑 {{ editingAgent.name }}</span>
          </div>
          <button @click="editingAgent=null" class="p-1 rounded-md hover:bg-muted text-muted-foreground"><svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18M6 6l12 12"/></svg></button>
        </div>
        <div class="p-4 space-y-4">
          <div><label class="text-sm font-medium mb-1.5 block">Agent 名称 <span class="text-destructive">*</span></label><input v-model="editName" class="w-full px-3 py-2 rounded-lg border border-border bg-background text-sm focus:outline-none focus:ring-1 focus:ring-primary" /></div>
          <div><label class="text-sm font-medium mb-1.5 block">描述（可选）</label><textarea v-model="editDesc" rows="3" class="w-full px-3 py-2 rounded-lg border border-border bg-background text-sm focus:outline-none focus:ring-1 focus:ring-primary resize-none"></textarea></div>
          <div class="flex items-center justify-between p-3 rounded-lg border border-border bg-card">
            <span class="text-sm">关联主目标</span>
            <button @click="editLinked=!editLinked" :class="['relative w-10 h-5 rounded-full transition-colors', editLinked ? 'bg-emerald-500' : 'bg-input']">
              <span :class="['absolute top-0.5 w-4 h-4 rounded-full bg-background border border-border shadow-sm transition-all', editLinked ? 'left-[22px]' : 'left-0.5']"></span>
            </button>
          </div>
          <p v-if="editError" class="text-xs text-destructive">{{ editError }}</p>
        </div>
        <div class="flex items-center justify-end gap-2 p-4 border-t border-border">
          <button @click="editingAgent=null" class="px-4 py-2 rounded-lg text-sm text-muted-foreground hover:bg-muted">取消</button>
          <button @click="handleEditSave" :disabled="editSaving||!editName.trim()" class="flex items-center gap-1.5 px-4 py-2 rounded-lg bg-primary text-primary-foreground text-sm hover:bg-primary/90 disabled:opacity-50">
            <svg v-if="editSaving" class="h-4 w-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg>保存</button>
        </div>
      </div>
    </div>

    <!-- Delete Modal -->
    <div v-if="deletingAgent" class="fixed inset-0 z-50 bg-black/50 flex items-center justify-center" @click="!delSaving&&(deletingAgent=null)">
      <div class="bg-background rounded-xl border border-border shadow-xl w-full max-w-sm mx-4 p-6" @click.stop>
        <h3 class="font-medium mb-2">删除 Agent</h3>
        <p class="text-sm text-muted-foreground mb-1">确定要删除「{{ deletingAgent.name }}」吗？</p>
        <p class="text-xs text-muted-foreground/60 mb-4">此操作不可撤销，与该 Agent 的对话历史也将丢失。</p>
        <div class="flex items-center justify-end gap-2">
          <button @click="deletingAgent=null" :disabled="delSaving" class="px-4 py-2 rounded-lg text-sm text-muted-foreground hover:bg-muted disabled:opacity-50">取消</button>
          <button @click="handleDelete" :disabled="delSaving" class="flex items-center gap-1.5 px-4 py-2 rounded-lg bg-red-600 text-white text-sm hover:bg-red-700 disabled:opacity-50">
            <svg v-if="delSaving" class="h-4 w-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg>删除</button>
        </div>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, onMounted } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { agentsApi } from "@/api/index.js"

const myAgents = ref([]); const loading = ref(true); const generating = ref(null)
const creatingRole = ref(null); const editingAgent = ref(null); const deletingAgent = ref(null)
const newName = ref(""); const newDesc = ref(""); const newLinked = ref(true); const creating = ref(false); const createError = ref("")
const editName = ref(""); const editDesc = ref(""); const editLinked = ref(false); const editSaving = ref(false); const editError = ref("")
const delSaving = ref(false); const showTip = ref(false)

const templates = [
  { title:"知识教练型", desc:"专业的学科辅导，提供结构化学习建议", color:"bg-blue-500/10 text-blue-600", iconHtml:'<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M16 7a4 4 0 0 0-8 0v4a4 4 0 0 0 8 0V7z"/><path d="M12 17v3"/></svg>' },
  { title:"心理陪伴型", desc:"情绪支持与心理健康关怀", color:"bg-pink-500/10 text-pink-600", iconHtml:'<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z"/></svg>' },
  { title:"效率监督型", desc:"督促执行，提供时间管理建议", color:"bg-orange-500/10 text-orange-600", iconHtml:'<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M13 2L3 14h9l-1 8 10-12h-9l1-8z"/></svg>' },
  { title:"自定义", desc:"完全由你自己定义角色的行为方式", color:"bg-purple-500/10 text-purple-600", iconHtml:'<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>' },
]

function roleIcon(role) { const t=templates.find(t=>t.title===role); return t?t.iconHtml:'<svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>' }
function roleColor(role) { const t=templates.find(t=>t.title===role); return t?t.color:"bg-muted text-muted-foreground" }

onMounted(loadAgents)
async function loadAgents() { try { const res=await agentsApi.list(); if(res.code===200&&res.data) myAgents.value=res.data.agents||[] } catch {} finally { loading.value=false } }

async function handleGenerateReport(id) { generating.value=id; try { const res=await agentsApi.generateReport(id,"weekly_assessment"); if(res.code===200) alert("✅ 能力报告已生成，可在个人中心「评估报告中心」查看。"); else alert(res.message||"生成失败") } catch { alert("网络错误") } finally { generating.value=null } }

async function handleCreate() {
  if(!newName.value.trim()){createError.value="请输入 Agent 名称";return}; creating.value=true; createError.value=""
  try { const res=await agentsApi.create({name:newName.value.trim(),role:creatingRole.value,description:newDesc.value.trim()||undefined,linked_to_main_goal:newLinked.value}); if(res.code===200){creatingRole.value=null;newName.value="";newDesc.value="";newLinked.value=true;await loadAgents()} else createError.value=res.message||"创建失败" } catch { createError.value="网络错误" } finally { creating.value=false }
}

async function handleEditSave() {
  if(!editName.value.trim()){editError.value="名称不能为空";return}; editSaving.value=true; editError.value=""
  try { const res=await agentsApi.update(editingAgent.value.agent_id,{name:editName.value.trim(),description:editDesc.value.trim()||undefined,linked_to_main_goal:editLinked.value}); if(res.code===200){editingAgent.value=null;await loadAgents()} else editError.value=res.message||"更新失败" } catch { editError.value="网络错误" } finally { editSaving.value=false }
}

async function handleDelete() { delSaving.value=true; try { await agentsApi.delete(deletingAgent.value.agent_id); deletingAgent.value=null; await loadAgents() } catch { alert("删除失败") } finally { delSaving.value=false } }

function openEdit(a) { editingAgent.value=a; editName.value=a.name; editDesc.value=a.description||""; editLinked.value=a.linked_to_main_goal }
</script>
