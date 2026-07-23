<template>
  <AppLayout>
    <div class="h-[calc(100vh-3rem)] relative">
      <div class="h-full flex flex-col">
        <div class="flex-1 overflow-y-auto p-6">
          <div class="max-w-3xl mx-auto space-y-4">
            <div v-if="loadingHistory" class="flex items-center justify-center py-20">
              <svg class="h-6 w-6 animate-spin text-muted-foreground" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg>
            </div>
            <template v-else>
              <div v-for="msg in messages" :key="msg.id" class="flex gap-3" :class="msg.role === 'user' ? 'justify-end' : 'justify-start'">
                <div v-if="msg.role === 'assistant'" class="flex-shrink-0 w-8 h-8 rounded-full bg-primary/10 flex items-center justify-center mt-[5px]">
                  <svg class="h-4 w-4 text-primary" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9.937 15.5A2 2 0 0 0 8.5 14.063l-6.135-1.582a.5.5 0 0 1 0-.962L8.5 9.936A2 2 0 0 0 9.937 8.5l1.582-6.135a.5.5 0 0 1 .963 0L14.063 8.5A2 2 0 0 0 15.5 9.937l6.135 1.581a.5.5 0 0 1 0 .964L15.5 14.063A2 2 0 0 0 14.063 15.5l-1.582 6.135a.5.5 0 0 1-.963 0z"/></svg>
                </div>
                <div class="max-w-[80%]">
                  <div class="px-4 py-3 rounded-lg whitespace-pre-line text-sm" :class="msg.role === 'user' ? 'bg-primary text-primary-foreground' : 'bg-muted'">
                    {{ msg.content }}
                  </div>
                  <!-- PlanSummaryCard: 规划草案卡片 -->
                  <div v-if="msg.draft" class="mt-2 border border-border rounded-lg p-4 bg-card space-y-3">
                    <div class="flex items-center gap-2 mb-1">
                      <svg class="h-4 w-4 text-primary" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
                      <span class="text-sm font-medium">规划草案</span>
                      <span class="text-[10px] px-1.5 py-0.5 rounded-full bg-primary/10 text-primary">{{ msg.draft.duration_weeks || "?" }}周</span>
                    </div>
                    <p v-if="msg.draft.goal" class="text-xs text-muted-foreground">目标：{{ msg.draft.goal }}</p>
                    <p v-if="msg.draft.daily_hours || msg.draft.dailyHours" class="text-xs text-muted-foreground">每日可用：{{ msg.draft.daily_hours || msg.draft.dailyHours }}h</p>
                    <div class="space-y-2 max-h-48 overflow-y-auto">
                      <div v-for="(ph, i) in (msg.draft.phases || [])" :key="i" class="p-2 rounded-md border border-border bg-background/50">
                        <p class="text-xs font-medium">{{ ph.name }}</p>
                        <p v-if="ph.description" class="text-[10px] text-muted-foreground mt-0.5">{{ ph.description }}</p>
                        <p class="text-[10px] text-muted-foreground mt-0.5">第{{ ph.week_start }}-{{ ph.week_end }}周{{ (ph.daily_hours || ph.dailyHours) ? " · " + (ph.daily_hours || ph.dailyHours) + "h/天" : "" }}</p>
                        <div class="mt-1 space-y-0.5">
                          <p v-if="(ph.goals||[]).length > 0" class="text-[10px] text-blue-600">📌 目标：{{ ph.goals.map(g => g.title + (g.target ? "→" + g.target : "")).join("、") }}</p>
                          <p v-if="(ph.daily_tasks||[]).length > 0" class="text-[10px] text-green-600">📋 每日：{{ ph.daily_tasks.map(d => d.title).join("、") }}</p>
                          <p v-if="(ph.weekly_tasks||[]).length > 0" class="text-[10px] text-purple-600">📆 周任务：{{ ph.weekly_tasks.map(w => w.title + (w.schedule ? " [" + w.schedule + "]" : "")).join("、") }}</p>
                          <p v-if="(ph.milestones||[]).length > 0" class="text-[10px] text-red-600">📅 节点：{{ ph.milestones.map(m => (m.date||"") + " " + m.title).join("、") }}</p>
                        </div>
                        <p v-if="!(ph.goals||[]).length && !(ph.daily_tasks||[]).length && !(ph.weekly_tasks||[]).length && !(ph.milestones||[]).length" class="text-[10px] text-muted-foreground mt-0.5">{{ (ph.tasks||[]).length }}项任务</p>
                      </div>
                    </div>
                    <div class="flex gap-2 pt-1">
                      <button @click="confirmPlan()" :disabled="savingDraft"
                        class="flex items-center gap-1 px-3 py-1.5 rounded-md bg-primary text-primary-foreground text-xs hover:bg-primary/90 disabled:opacity-50 transition-colors">
                        <svg v-if="savingDraft" class="h-3 w-3 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg>
                        <svg v-else class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                        确认规划
                      </button>
                      <button @click="adjustPlan(msg)"
                        class="flex items-center gap-1 px-3 py-1.5 rounded-md border border-border text-xs text-muted-foreground hover:bg-muted transition-colors">
                        <svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                        再调整
                      </button>
                    </div>
                  </div>
                </div>
              </div>
              <!-- pendingSupplement: AI补充确认卡片 -->
              <div v-if="pendingSupplement" class="max-w-3xl mx-auto">
                <div class="border border-amber-200 dark:border-amber-800 rounded-lg p-4 bg-amber-50 dark:bg-amber-950/20 mt-4 space-y-3">
                  <div class="flex items-center gap-2">
                    <svg class="h-4 w-4 text-amber-600" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9.937 15.5A2 2 0 0 0 8.5 14.063l-6.135-1.582a.5.5 0 0 1 0-.962L8.5 9.936A2 2 0 0 0 9.937 8.5l1.582-6.135a.5.5 0 0 1 .963 0L14.063 8.5A2 2 0 0 0 15.5 9.937l6.135 1.581a.5.5 0 0 1 0 .964L15.5 14.063A2 2 0 0 0 14.063 15.5l-1.582 6.135a.5.5 0 0 1-.963 0z"/></svg>
                    <span class="text-sm font-medium text-amber-800 dark:text-amber-200">AI 补充了以下内容</span>
                  </div>
                  <p class="text-xs text-amber-700 dark:text-amber-300">你的规划缺少部分维度的内容，AI 已自动补充。请在确认前查看：</p>
                  <div class="space-y-2 max-h-48 overflow-y-auto">
                    <div v-for="(check, i) in pendingSupplement.supplements" :key="i" class="p-2 rounded-md border border-amber-200 dark:border-amber-700 bg-white dark:bg-amber-950/40">
                      <p class="text-xs font-medium">{{ check.name }}</p>
                      <div class="mt-1 space-y-0.5">
                        <p v-if="!check.has_goals" class="text-[10px] text-amber-600">🆕 补充了阶段目标</p>
                        <p v-if="!check.has_daily_tasks" class="text-[10px] text-amber-600">🆕 补充了每日任务</p>
                        <p v-if="!check.has_milestones" class="text-[10px] text-amber-600">🆕 补充了重要节点</p>
                      </div>
                    </div>
                  </div>
                  <div class="flex gap-2 pt-1">
                    <button @click="confirmSupplement" :disabled="savingDraft"
                      class="flex items-center gap-1 px-3 py-1.5 rounded-md bg-amber-600 text-white text-xs hover:bg-amber-700 disabled:opacity-50 transition-colors">
                      <svg v-if="savingDraft" class="h-3 w-3 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg>
                      <svg v-else class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                      确认补充内容并保存
                    </button>
                    <button @click="rejectSupplement" :disabled="savingDraft"
                      class="flex items-center gap-1 px-3 py-1.5 rounded-md border border-border text-xs text-muted-foreground hover:bg-muted transition-colors">
                      <svg class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                      再调整
                    </button>
                  </div>
                </div>
              </div>
              <div v-if="sending || reportLoading || extractLoading" class="flex gap-3">
                <div class="flex-shrink-0 w-8 h-8 rounded-full bg-primary/10 flex items-center justify-center mt-[5px]">
                  <svg class="h-4 w-4 text-primary" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9.937 15.5A2 2 0 0 0 8.5 14.063l-6.135-1.582a.5.5 0 0 1 0-.962L8.5 9.936A2 2 0 0 0 9.937 8.5l1.582-6.135a.5.5 0 0 1 .963 0L14.063 8.5A2 2 0 0 0 15.5 9.937l6.135 1.581a.5.5 0 0 1 0 .964L15.5 14.063A2 2 0 0 0 14.063 15.5l-1.582 6.135a.5.5 0 0 1-.963 0z"/></svg>
                </div>
                <div class="max-w-[80%] rounded-lg px-4 py-3 bg-muted">
                  <svg class="h-4 w-4 animate-spin text-muted-foreground" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg>
                </div>
              </div>
            </template>
            <div ref="messagesEndRef"></div>
          </div>
        </div>

        <!-- 底部输入区 -->
        <div class="p-4 pt-2 border-t border-border flex-shrink-0">
          <div class="max-w-3xl mx-auto">
            <div class="flex items-center gap-2 mb-2 px-0.5">
              <span v-if="pendingDraft" class="text-[10px] text-green-600 bg-green-50 dark:bg-green-950/30 px-1.5 py-0.5 rounded-full border border-green-200 dark:border-green-800">有待确认的规划</span>
              <div class="flex-1"></div>
              <button @click="handleExtractPlan" :disabled="!conv.currentId || extractLoading || sending"
                class="flex items-center gap-1 px-2.5 py-1.5 rounded-md text-xs border border-border hover:bg-muted transition-colors disabled:opacity-30 disabled:cursor-not-allowed">
                <svg v-if="extractLoading" class="h-3.5 w-3.5 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg>
                <svg v-else class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                确认AI规划
              </button>
              <!-- 日报三态按钮：总结日报 / 确认日报 / 提取日报 -->
              <button v-if="dailyReviewPhase === 'idle'" @click="handleDailyReport" :disabled="reportLoading || sending"
                class="flex items-center gap-1 px-2.5 py-1.5 rounded-md text-xs border border-border hover:bg-muted transition-colors disabled:opacity-30">
                <svg v-if="reportLoading" class="h-3.5 w-3.5 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg>
                <svg v-else class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 22h16a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2H8a2 2 0 0 0-2 2v16a2 2 0 0 1-2 2Zm0 0a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2h2"/></svg>
                总结日报
              </button>
              <button v-if="dailyReviewPhase === 'report' && dailyReportData" @click="handleFinalizeDailyReport" :disabled="finalizing"
                class="flex items-center gap-1 px-2.5 py-1.5 rounded-md text-xs bg-green-600 text-white hover:bg-green-700 disabled:opacity-50">
                <svg v-if="finalizing" class="h-3.5 w-3.5 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg>
                <svg v-else class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                确认日报
              </button>
              <button v-if="dailyReviewPhase === 'extract'" @click="handleExtractDailyReport" :disabled="extractLoading || sending"
                class="flex items-center gap-1 px-2.5 py-1.5 rounded-md text-xs border border-amber-300 bg-amber-50 text-amber-700 hover:bg-amber-100 dark:border-amber-700 dark:bg-amber-950/30 dark:text-amber-400 disabled:opacity-50">
                <svg v-if="extractLoading" class="h-3.5 w-3.5 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg>
                <svg v-else class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                提取日报
              </button>
            </div>
            <div class="flex gap-2">
              <input v-model="input" @keyup.enter="handleSend()" :disabled="sending"
                :placeholder="hasProfile ? '输入你的问题...' : '输入你的目标，或直接提问...'"
                class="flex-1 px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring disabled:opacity-50" />
              <button @click="handleSend()" :disabled="sending || !input.trim()"
                class="px-4 py-2.5 rounded-md bg-primary text-primary-foreground hover:bg-primary/90 transition-colors disabled:opacity-50">
                <svg v-if="sending" class="h-4 w-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg>
                <svg v-else class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 2L11 13M22 2l-7 20-4-9-9-4 20-7z"/></svg>
              </button>
            </div>
          </div>
        </div>
      </div>
      <ConversationList :loading="convLoading" @select="selectConversation" @new="newConversation" />
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, watch, onMounted, nextTick } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import ConversationList from "@/components/ConversationList.vue"
import { agentApi, memoryApi } from "@/api/index.js"
import { useConversationStore } from "@/store/index.js"

const conv = useConversationStore()
const messages = ref([]); const input = ref(""); const sending = ref(false)
const loadingHistory = ref(true); const convLoading = ref(true)
const hasProfile = ref(null); const savingDraft = ref(false)
const pendingDraft = ref(null); const pendingSupplement = ref(null)
const lastUpdated = ref(null); const extractLoading = ref(false)
const reportLoading = ref(false); const finalizing = ref(false)
const dailyReviewActive = ref(false); const dailyReportData = ref(null)
// 日报三态: 'idle' | 'report'(确认日报) | 'extract'(提取日报)
const dailyReviewPhase = ref('idle')
const messagesEndRef = ref(null); let nextId = 1

// pendingDraft 持久化
watch(pendingDraft, (v) => {
  if (v) localStorage.setItem("aethel_pending_draft", JSON.stringify(v))
  else localStorage.removeItem("aethel_pending_draft")
})

onMounted(async () => {
  const saved = localStorage.getItem("aethel_pending_draft")
  if (saved) { try { pendingDraft.value = JSON.parse(saved) } catch {} }
  // 检查currentId是否已存在（store从localStorage恢复）
  if (!conv.currentId) conv.createNewConversation()
  await loadMessages()  // 始终主动加载，不依赖watch
  await loadConversationList()
})

watch(() => conv.currentId, async (newId, oldId) => {
  if (newId && newId !== oldId) { pendingDraft.value = null; pendingSupplement.value = null; await loadMessages() }
})

async function loadConversationList() {
  convLoading.value = true
  try {
    const res = await memoryApi.getRecentConversations(20)
    if (res.data?.conversations) conv.setConversations(res.data.conversations.map(c => ({
      id: c.conversation_id, title: c.messages?.[0]?.content?.slice(0,20) || "新对话", date: c.created_at || new Date().toISOString()
    })))
  } catch {}
  finally { convLoading.value = false }
}

async function loadMessages() {
  loadingHistory.value = true; nextId = 1; messages.value = []
  try {
    const profileRes = await memoryApi.getProfile()
    const exists = profileRes.code === 200 && profileRes.data !== null
    hasProfile.value = exists
    if (exists && profileRes.data?.lastUpdated) lastUpdated.value = profileRes.data.lastUpdated
    const res = await memoryApi.getRecentConversations(20)
    const historyMsgs = []
    if (res.data?.conversations) {
      for (const c of res.data.conversations) {
        if (c.conversation_id === conv.currentId) {
          for (const m of c.messages) historyMsgs.push({ id: nextId++, role: m.role, content: m.content })
          break
        }
      }
    }
    if (historyMsgs.length > 0) messages.value = historyMsgs
    else if (!exists) messages.value = [{ id: nextId++, role: "assistant", content: "你好！我是你的 private agent 👋\n\n看起来你还没有设定目标。你可以：\n- 一句话告诉我你的目标，我直接生成方案\n- 或者我提问你回答，我们一起完善规划\n\n试着告诉我你的想法吧！" }]
    else messages.value = [{ id: nextId++, role: "assistant", content: "你好！我是你的 private agent 👋\n今天有什么我可以帮助你的吗？" }]
  } catch {
    messages.value = [{ id: nextId++, role: "assistant", content: "你好！我是你的 private agent 👋\n今天有什么我可以帮助你的吗？" }]
    hasProfile.value = false
  } finally { loadingHistory.value = false; scrollToBottom() }
}

function scrollToBottom() { nextTick(() => messagesEndRef.value?.scrollIntoView({ behavior: "smooth" })) }

async function handleSend(text) {
  const msg = (text || input.value).trim()
  if (!msg || sending.value) return
  // 确认规划快捷输入
  if (pendingDraft.value && (msg === "确认" || msg === "确认规划")) {
    try { await confirmPlan(); input.value = "" } catch {}
    return
  }
  // 日报三态：用户发了消息 → 确认日报 → 提取日报
  if (dailyReviewPhase.value === 'report') {
    dailyReviewPhase.value = 'extract'
  }
  messages.value.push({ id: nextId++, role: "user", content: msg }); sending.value = true
  try {
    const res = await agentApi.chat(msg, conv.currentId || undefined)
    if (res.data?.conversation_id) conv.setCurrentId(res.data.conversation_id)
    input.value = ""
    if (res.data) {
      const reply = res.data.reply
      const cleanReply = reply.replace(/\[SAVE_PLAN\][\s\S]*?(\[\/SAVE_PLAN\]|$)/, "").trim()
      messages.value.push({ id: nextId++, role: "assistant", content: cleanReply || reply })
      if (res.data.has_profile) hasProfile.value = true
      loadConversationList()
    } else { messages.value.push({ id: nextId++, role: "assistant", content: res.message || "抱歉，我暂时无法回复。" }) }
  } catch (err) {
    console.error("[ChatError]", err?.name, err?.message, err)
    if (err?.name === "AbortError" || err?.name === "TimeoutError") { messages.value.push({ id: nextId++, role: "assistant", content: "请求超时，回复可能已保存，刷新页面查看最新消息。" }) }
    else if (err?.name === "SyntaxError") { messages.value.push({ id: nextId++, role: "assistant", content: "服务器返回了异常格式，数据已保存，刷新页面可查看最新回复。" }) }
    else if (err?.message && (err.message.includes("400") || err.message.includes("500") || err.message.includes("401"))) { messages.value.push({ id: nextId++, role: "assistant", content: err.message }) }
    else { messages.value.push({ id: nextId++, role: "assistant", content: "网络连接失败，请检查网络后重试。" }) }
  } finally { sending.value = false; scrollToBottom() }
}

async function confirmPlan() {
  if (!pendingDraft.value) return; savingDraft.value = true
  try {
    const check = await agentApi.checkDraft({ phases: pendingDraft.value.phases })
    if (check.data && !check.data.complete) {
      pendingSupplement.value = { draft: { ...pendingDraft.value, phases: check.data.phases }, supplements: check.data.phase_checks }
      pendingDraft.value = null; savingDraft.value = false; return
    }
    await savePlan(pendingDraft.value)
  } catch { messages.value.push({ id: nextId++, role: "assistant", content: "网络错误，请稍后再试。" }) }
  finally { savingDraft.value = false }
}

async function confirmSupplement() {
  if (!pendingSupplement.value) return; savingDraft.value = true
  try { await savePlan(pendingSupplement.value.draft); pendingSupplement.value = null }
  catch { messages.value.push({ id: nextId++, role: "assistant", content: "保存失败，请稍后再试。" }) }
  finally { savingDraft.value = false }
}

function rejectSupplement() {
  if (!pendingSupplement.value) return
  pendingDraft.value = pendingSupplement.value.draft; pendingSupplement.value = null
  messages.value.push({ id: nextId++, role: "assistant", content: "好的，你觉得哪里不合适？比如时间太多、阶段划分不合理，或者目标需要调整？" })
}

async function savePlan(draft) {
  if (!draft.goal || !draft.duration_weeks || !draft.daily_hours) {
    messages.value.push({ id: nextId++, role: "assistant", content: "⚠️ 规划数据不完整，缺少必要字段（目标/周数/每日时长），请重新确认。" }); return
  }
  const res = await agentApi.generatePlan({ goal: draft.goal, duration_weeks: draft.duration_weeks, daily_hours: draft.daily_hours, phases: draft.phases })
  if (res.code === 200) {
    messages.value.push({ id: nextId++, role: "assistant", content: "✅ 规划已确认保存！可以在「我的规划」页面查看详情。\n\n个人档案已生成，可在个人中心查看和校正。" })
    hasProfile.value = true; pendingDraft.value = null; loadConversationList()
  } else {
    messages.value.push({ id: nextId++, role: "assistant", content: "保存规划失败：" + (res.message || "请稍后再试。") })
  }
}

function adjustPlan(msg) {
  pendingDraft.value = null
  messages.value = messages.value.map(m => m === msg ? { ...m, draft: undefined } : m)
  messages.value.push({ id: nextId++, role: "assistant", content: "好的，你觉得哪里不合适？比如时间太多、阶段划分不合理，或者目标需要调整？" })
  scrollToBottom()
}

async function handleExtractPlan() {
  if (!conv.currentId || extractLoading.value) return; extractLoading.value = true
  try {
    const res = await agentApi.extractPlan(conv.currentId)
    if (res.code === 200 && res.data) {
      const d = res.data; const draft = { goal: d.goal || "", duration_weeks: d.duration_weeks || 12, daily_hours: d.daily_hours || 3, phases: d.phases || [] }
      pendingDraft.value = draft
      messages.value.push({ id: nextId++, role: "assistant", content: "已根据对话内容生成规划草案，请确认下方规划是否合适：", draft })
    } else { messages.value.push({ id: nextId++, role: "assistant", content: "提取规划失败：" + (res.message || "请稍后再试") }) }
  } catch (err) {
    console.error("[ExtractPlanError]", err?.name, err?.message)
    messages.value.push({ id: nextId++, role: "assistant", content: err?.name === "AbortError" ? "提取规划超时，AI生成的内容仍在对话中，可刷新后重试。" : "提取规划失败，请稍后再试。" })
  } finally { extractLoading.value = false; scrollToBottom() }
}

async function handleDailyReport() {
  if (reportLoading.value) return; reportLoading.value = true; dailyReviewActive.value = true; dailyReviewPhase.value = 'report'
  try {
    const res = await agentApi.dailyReview()
    if (res.code === 200 && res.data) {
      const data = res.data; const reply = data.reply || "已生成日报。"
      dailyReportData.value = { reply, json_data: data.json_data || {} }
      messages.value.push({ id: nextId++, role: "assistant", content: reply })
      if (data.fallback) {
        const fb = ["（AI 洞察暂不可用，显示原始数据）"]
        if (data.json_data?.pomodoro_count !== undefined) fb.push("🍅 番茄钟：" + data.json_data.pomodoro_count + " 个（" + data.json_data.pomodoro_minutes + "min）")
        if (data.json_data?.todo_total !== undefined) fb.push("📋 待办：" + data.json_data.todo_completed + "/" + data.json_data.todo_total)
        messages.value.push({ id: nextId++, role: "assistant", content: fb.join("\n") })
      }
    } else {
      messages.value.push({ id: nextId++, role: "assistant", content: "暂无今日报告数据。" }); dailyReviewActive.value = false; dailyReviewPhase.value = 'idle'
    }
  } catch { messages.value.push({ id: nextId++, role: "assistant", content: "获取日报失败，请稍后再试。" }); dailyReviewActive.value = false; dailyReviewPhase.value = 'idle' }
  finally { reportLoading.value = false; scrollToBottom() }
}

async function handleExtractDailyReport() {
  if (!conv.currentId || extractLoading.value) return
  extractLoading.value = true
  try {
    const res = await agentApi.extractDailyReview({ conversation_id: conv.currentId })
    if (res.code === 200 && res.data?.reply) {
      // 以消息形式推入对话
      messages.value.push({ id: nextId++, role: "assistant", content: res.data.reply })
      // 更新 dailyReportData 供确认按钮使用（含 json_data 确保完整数据保存）
      dailyReportData.value = {
        reply: res.data.reply,
        json_data: res.data.json_data || {},
      }
      // 切换到确认日报
      dailyReviewPhase.value = 'report'
      loadConversationList()
    } else {
      messages.value.push({ id: nextId++, role: "assistant", content: "提取日报失败：" + (res.message || "请稍后再试") })
    }
  } catch {
    messages.value.push({ id: nextId++, role: "assistant", content: "提取日报失败，请稍后再试。" })
  }
  finally { extractLoading.value = false; scrollToBottom() }
}

async function handleFinalizeDailyReport() {
  if (!dailyReportData.value || finalizing.value) return
  finalizing.value = true
  try {
    // 如果有提取后的最终版 reply，用它保存；否则用初始版
    const replyText = dailyReportData.value.reply || ""
    const res = await agentApi.finalizeDailyReview({
      reply: replyText,
      json_data: dailyReportData.value.json_data || {},
      adjustment_summary: "日报确认",
      conversation_id: conv.currentId,
    })
    if (res.code === 200 && res.data?.saved) {
      const infoText = res.data.info_package_updated ? "个人档案已更新。" : "个人档案更新未完成，请稍后再试或继续对话触发更新。"
      messages.value.push({ id: nextId++, role: "assistant", content: "✅ 日报已保存！" + infoText })
      dailyReportData.value = null; dailyReviewActive.value = false; dailyReviewPhase.value = 'idle'
    } else { messages.value.push({ id: nextId++, role: "assistant", content: "保存日报失败，请稍后再试。" }) }
  } catch { messages.value.push({ id: nextId++, role: "assistant", content: "保存日报失败，请稍后再试。" }) }
  finally { finalizing.value = false; scrollToBottom() }
}

function newConversation() { conv.createNewConversation(); messages.value = []; pendingDraft.value = null }
function selectConversation(id) { if (id !== conv.currentId) conv.setCurrentId(id) }
</script>
