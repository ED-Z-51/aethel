<template>
  <AppLayout>
    <div class="h-[calc(100vh-3rem)] relative">
      <div class="h-full flex flex-col">
        <!-- Messages -->
        <div class="flex-1 overflow-y-auto p-6">
          <div class="max-w-3xl mx-auto space-y-4">
            <div v-if="loadingHistory||greeting" class="flex items-center justify-center py-20"><svg class="h-6 w-6 animate-spin text-muted-foreground" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg></div>
            <template v-else>
              <div v-for="msg in messages" :key="msg.id" class="flex gap-3" :class="msg.role==='user'?'justify-end':'justify-start'">
                <div v-if="msg.role==='assistant'" class="flex-shrink-0 w-8 h-8 rounded-full bg-primary/10 flex items-center justify-center mt-[5px]">
                  <svg class="h-4 w-4 text-primary" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9.937 15.5A2 2 0 0 0 8.5 14.063l-6.135-1.582a.5.5 0 0 1 0-.962L8.5 9.936A2 2 0 0 0 9.937 8.5l1.582-6.135a.5.5 0 0 1 .963 0L14.063 8.5A2 2 0 0 0 15.5 9.937l6.135 1.581a.5.5 0 0 1 0 .964L15.5 14.063A2 2 0 0 0 14.063 15.5l-1.582 6.135a.5.5 0 0 1-.963 0z"/></svg>
                </div>
                <div class="max-w-[80%]">
                  <div class="px-4 py-3 rounded-lg whitespace-pre-line text-sm" :class="msg.role==='user'?'bg-primary text-primary-foreground':'bg-muted'">{{ msg.content }}</div>
                </div>
              </div>
            </template>
            <!-- sending indicator -->
            <div v-if="sending" class="flex gap-3">
              <div class="flex-shrink-0 w-8 h-8 rounded-full bg-primary/10 flex items-center justify-center mt-[5px]">
                <svg class="h-4 w-4 text-primary" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9.937 15.5A2 2 0 0 0 8.5 14.063l-6.135-1.582a.5.5 0 0 1 0-.962L8.5 9.936A2 2 0 0 0 9.937 8.5l1.582-6.135a.5.5 0 0 1 .963 0L14.063 8.5A2 2 0 0 0 15.5 9.937l6.135 1.581a.5.5 0 0 1 0 .964L15.5 14.063A2 2 0 0 0 14.063 15.5l-1.582 6.135a.5.5 0 0 1-.963 0z"/></svg>
              </div>
              <div class="max-w-[80%] rounded-lg px-4 py-3 bg-muted"><svg class="h-4 w-4 animate-spin text-muted-foreground" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg></div>
            </div>
            <div ref="messagesEndRef"></div>
          </div>
        </div>
        <!-- Input -->
        <div class="p-4 border-t border-border flex-shrink-0">
          <div class="max-w-3xl mx-auto">
            <div class="flex gap-2">
              <input v-model="input" @keyup.enter="handleSend" :disabled="sending"
                :placeholder="'对 '+(agentInfo?.name||'Agent')+' 说点什么...'"
                class="flex-1 px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring disabled:opacity-50" />
              <button @click="handleSend" :disabled="sending||!input.trim()"
                class="px-4 py-2.5 rounded-md bg-primary text-primary-foreground hover:bg-primary/90 transition-colors disabled:opacity-50">
                <svg v-if="sending" class="h-4 w-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg>
                <svg v-else class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 2L11 13M22 2l-7 20-4-9-9-4 20-7z"/></svg>
              </button>
            </div>
          </div>
        </div>
      </div>
      <!-- Conversation List (same style as private agent) -->
      <div class="absolute right-6 top-0 h-full flex flex-col items-end justify-start pt-[calc(10vh-50px)] z-50 pointer-events-none">
        <div v-if="!panelOpen" class="flex items-center gap-0.5 px-2 py-1.5 rounded-full border border-border bg-card shadow-sm pointer-events-auto">
          <button @click="newConversation" class="p-1.5 rounded-full text-muted-foreground hover:text-foreground hover:bg-muted transition-colors"><svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg></button>
          <button class="p-1.5 rounded-full text-muted-foreground hover:text-foreground hover:bg-muted transition-colors"><svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><path d="m21 21-4.35-4.35"/></svg></button>
          <button @click="panelOpen=true" class="p-1.5 rounded-full text-muted-foreground hover:text-foreground hover:bg-muted transition-colors"><svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2"/><path d="M9 3v18"/></svg></button>
        </div>
        <div v-if="panelOpen" class="absolute right-0 top-0 pt-[calc(10vh-50px)] pr-4 pointer-events-auto">
          <div class="rounded-xl border border-border bg-card shadow-md flex flex-col overflow-hidden" style="height:80vh;width:17rem">
            <div class="flex items-center justify-between px-4 py-3 border-b border-border flex-shrink-0">
              <span class="text-sm font-medium">对话历史</span>
              <button @click="panelOpen=false" class="p-1 rounded-md text-muted-foreground hover:text-foreground hover:bg-muted transition-colors"><svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2"/><path d="M9 3v18"/></svg></button>
            </div>
            <div class="px-4 py-2 flex-shrink-0">
              <div class="flex items-center gap-2 px-3 py-1.5 rounded-md bg-muted/50 text-muted-foreground text-xs"><svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><path d="m21 21-4.35-4.35"/></svg><span>搜索对话</span></div>
            </div>
            <div class="flex-1 overflow-y-auto px-2 py-1 space-y-0.5">
              <p v-if="convList.length===0" class="text-xs text-muted-foreground text-center py-8">暂无对话记录</p>
              <button v-for="c in convList" :key="c.id" @click="selectConv(c.id)"
                :class="['w-full text-left px-3 py-2 rounded-md text-sm transition-colors', convId===c.id ? 'bg-primary/10 text-primary' : 'text-muted-foreground hover:bg-muted hover:text-foreground']">
                <div class="flex items-start gap-2">
                  <svg class="h-3.5 w-3.5 mt-0.5 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2"/><path d="M9 3v18"/></svg>
                  <div class="min-w-0 flex-1"><p class="truncate text-xs">{{ c.title||"新对话" }}</p><p class="text-[10px] text-muted-foreground/60 mt-0.5">{{ fmtDate(c.date) }}</p></div>
                </div>
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, watch, onMounted, nextTick } from "vue"
import { useRoute } from "vue-router"
import AppLayout from "@/components/AppLayout.vue"
import { agentsApi } from "@/api/index.js"

const route = useRoute(); const agentId = route.params.agentId
const messages = ref([]); const input = ref(""); const sending = ref(false)
const loadingHistory = ref(true); const greeting = ref(false); const convId = ref(null)
const agentInfo = ref(null); const panelOpen = ref(false); const convList = ref([])
const messagesEndRef = ref(null); let nextId = 1; let greetingFetched = false

function makeConvId() { return "agent_"+agentId+"_"+Date.now()+"_"+Math.random().toString(36).slice(2,8) }
function loadConvList() { try { const r=localStorage.getItem("agent_conv_list_"+agentId); return r?JSON.parse(r):[] } catch { return [] } }
function saveConvToList(cid, title) {
  const key="agent_conv_list_"+agentId; const list=loadConvList()
  if(!list.some(c=>c.id===cid)) { list.unshift({id:cid,title,date:new Date().toISOString()}); localStorage.setItem(key,JSON.stringify(list.slice(0,30))); convList.value=list }
}
function fmtDate(d) { try { const dt=new Date(d); const n=new Date(); const diff=Math.floor((n.getTime()-dt.getTime())/86400000); if(diff===0) return "今天"; if(diff===1) return "昨天"; if(diff<7) return diff+"天前"; return (dt.getMonth()+1)+"/"+dt.getDate() } catch { return d } }

function saveChat() { if(!convId.value||messages.value.length===0||loadingHistory.value||greeting.value) return; localStorage.setItem("agent_chat_"+convId.value,JSON.stringify({messages:messages.value,agentInfo:agentInfo.value})) }
watch([messages,agentInfo,convId,loadingHistory,greeting],()=>{saveChat()})

onMounted(async () => {
  if(!agentId) return
  convList.value = loadConvList()
  const saved = localStorage.getItem("agent_conv_state_"+agentId)
  let cid
  if(saved) { try { const p=JSON.parse(saved); cid=p.conversationId||makeConvId(); if(p.agentInfo) agentInfo.value=p.agentInfo } catch { cid=makeConvId() } }
  else cid=makeConvId()
  convId.value=cid
  localStorage.setItem("agent_conv_state_"+agentId,JSON.stringify({conversationId:cid,agentInfo:agentInfo.value}))
  await loadMessages(cid)
})

async function loadMessages(cid) {
  loadingHistory.value=true; nextId=1
  try {
    const saved=localStorage.getItem("agent_chat_"+cid)
    if(saved) { const p=JSON.parse(saved); if(p.messages?.length>0) { messages.value=p.messages; if(p.agentInfo) agentInfo.value=p.agentInfo; loadingHistory.value=false; return } }
    await fetchGreeting(cid)
  } catch {} finally { loadingHistory.value=false }
}

async function fetchGreeting(cid) {
  if(greetingFetched) return; greetingFetched=true; greeting.value=true
  try {
    const res=await agentsApi.getGreeting(agentId)
    if(res.code===200&&res.data?.reply) { const m={id:nextId++,role:"assistant",content:res.data.reply}; messages.value=[m]; localStorage.setItem("agent_chat_"+cid,JSON.stringify({messages:[m],agentInfo:agentInfo.value})); saveConvToList(cid,res.data.reply.slice(0,20)); convList.value=loadConvList() }
  } catch {} finally { greeting.value=false }
}

async function handleSend() {
  const text=input.value.trim(); if(!text||sending.value) return
  messages.value.push({id:nextId++,role:"user",content:text}); input.value=""; sending.value=true
  try {
    const res=await agentsApi.chat(agentId,text,convId.value||undefined)
    if(res.code===200&&res.data) {
      messages.value.push({id:nextId++,role:"assistant",content:res.data.reply})
      convId.value=res.data.conversation_id; const info={name:res.data.agent_name,role:res.data.agent_role,description:res.data.agent_description}
      agentInfo.value=info; localStorage.setItem("agent_conv_state_"+agentId,JSON.stringify({conversationId:res.data.conversation_id,agentInfo:info}))
      saveConvToList(res.data.conversation_id,res.data.reply.slice(0,20))
    } else { messages.value.push({id:nextId++,role:"assistant",content:res.message||"抱歉，我暂时无法回复。"}) }
  } catch { messages.value.push({id:nextId++,role:"assistant",content:"网络连接失败，请检查网络后重试。"}) }
  finally { sending.value=false; nextTick(()=>messagesEndRef.value?.scrollIntoView({behavior:"smooth"})) }
}

function newConversation() {
  greetingFetched=false; const nid=makeConvId(); convId.value=nid; messages.value=[]
  localStorage.setItem("agent_conv_state_"+agentId,JSON.stringify({conversationId:nid,agentInfo:agentInfo.value}))
  fetchGreeting(nid)
}

function selectConv(cid) {
  if(cid===convId.value) return; convId.value=cid; panelOpen.value=false; messages.value=[]; greetingFetched.value=true; loadingHistory.value=true
  try { const saved=localStorage.getItem("agent_chat_"+cid); if(saved) { const p=JSON.parse(saved); if(p.messages?.length>0) { messages.value=p.messages; if(p.agentInfo) agentInfo.value=p.agentInfo } } } catch {} finally { loadingHistory.value=false }
}
</script>
