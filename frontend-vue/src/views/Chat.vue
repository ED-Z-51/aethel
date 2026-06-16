<template>
  <AppLayout>
    <div class="h-[calc(100vh-3rem)] relative">
      <div class="h-full flex flex-col">
        <div class="flex-1 overflow-y-auto p-6">
          <div class="max-w-3xl mx-auto space-y-4">
            <div v-if="loadingHistory" class="flex items-center justify-center py-20">
              <svg class="h-6 w-6 animate-spin text-muted-foreground" xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 12a9 9 0 1 1-6.219-8.56"/></svg>
            </div>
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
                  <!-- 规划草案卡片 -->
                  <div v-if="msg.draft" class="mt-2 border border-border rounded-lg p-4 bg-card space-y-3">
                    <div class="flex items-center gap-2 mb-1">
                      <svg xmlns="http://www.w3.org/2000/svg" class="h-4 w-4 text-primary" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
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
                        <div v-if="ph.goals?.length" class="mt-1"><p class="text-[10px] text-blue-600">?? 目标：{{ ph.goals.map(g => g.title + (g.target ? "→" + g.target : "")).join("、") }}</p></div>
                        <div v-if="ph.daily_tasks?.length" class="mt-1"><p class="text-[10px] text-green-600">?? 每日：{{ ph.daily_tasks.map(d => d.title).join("、") }}</p></div>
                        <div v-if="ph.milestones?.length" class="mt-1"><p class="text-[10px] text-red-600">?? 节点：{{ ph.milestones.map(m => (m.date || "") + " " + m.title).join("、") }}</p></div>
                      </div>
                    </div>
                    <div class="flex gap-2 pt-1">
                      <button @click="confirmPlan(msg)" :disabled="savingDraft"
                        class="flex items-center gap-1 px-3 py-1.5 rounded-md bg-primary text-primary-foreground text-xs hover:bg-primary/90 disabled:opacity-50 transition-colors">
                        <svg v-if="savingDraft" class="h-3 w-3 animate-spin" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10" fill="none" stroke="currentColor" stroke-width="4" stroke-dasharray="32" stroke-linecap="round"/></svg>
                        <svg v-else xmlns="http://www.w3.org/2000/svg" class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                        确认规划
                      </button>
                      <button @click="adjustPlan(msg)"
                        class="flex items-center gap-1 px-3 py-1.5 rounded-md border border-border text-xs text-muted-foreground hover:bg-muted transition-colors">
                        <svg xmlns="http://www.w3.org/2000/svg" class="h-3 w-3" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                        再调整
                      </button>
                    </div>
                  </div>
                </div>
              </div>
            </template>
            <div ref="messagesEnd"></div>
          </div>
        </div>
        <div class="p-4 pt-2 border-t border-border flex-shrink-0">
          <div class="max-w-3xl mx-auto">
            <!-- 工具栏 -->
            <div class="flex items-center gap-2 mb-2 px-0.5">
              <span v-if="hasPendingDraft" class="text-[10px] text-green-600 bg-green-50 dark:bg-green-950/30 px-1.5 py-0.5 rounded-full border border-green-200 dark:border-green-800">
                有待确认的规划
              </span>
              <div class="flex-1"></div>
              <button @click="extractPlan" :disabled="!conv.currentId || extractLoading || sending"
                class="flex items-center gap-1 px-2.5 py-1.5 rounded-md text-xs border border-border hover:bg-muted transition-colors disabled:opacity-30 disabled:cursor-not-allowed">
                <svg v-if="extractLoading" class="h-3.5 w-3.5 animate-spin" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10" fill="none" stroke="currentColor" stroke-width="4" stroke-dasharray="32" stroke-linecap="round"/></svg>
                <svg v-else xmlns="http://www.w3.org/2000/svg" class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                确认AI规划
              </button>
              <button v-if="!dailyReviewActive" @click="dailyReport" :disabled="reportLoading || sending"
                class="flex items-center gap-1 px-2.5 py-1.5 rounded-md text-xs border border-border hover:bg-muted transition-colors disabled:opacity-30">
                <svg v-if="reportLoading" class="h-3.5 w-3.5 animate-spin" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10" fill="none" stroke="currentColor" stroke-width="4" stroke-dasharray="32" stroke-linecap="round"/></svg>
                <svg v-else xmlns="http://www.w3.org/2000/svg" class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 22h16a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2H8a2 2 0 0 0-2 2v16a2 2 0 0 1-2 2Zm0 0a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2h2"/></svg>
                总结日报
              </button>
              <button v-if="dailyReviewActive && dailyReportData" @click="finalizeDailyReport" :disabled="finalizing"
                class="flex items-center gap-1 px-2.5 py-1.5 rounded-md text-xs bg-green-600 text-white hover:bg-green-700 disabled:opacity-50">
                <svg v-if="finalizing" class="h-3.5 w-3.5 animate-spin" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10" fill="none" stroke="currentColor" stroke-width="4" stroke-dasharray="32" stroke-linecap="round"/></svg>
                <svg v-else xmlns="http://www.w3.org/2000/svg" class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                确认日报
              </button>
            </div>
            <div class="flex gap-2">
              <input v-model="input" @keyup.enter="handleSend" :disabled="sending"
                :placeholder="hasProfile ? '输入你的问题...' : '输入你的目标，或直接提问...'"
                class="flex-1 px-4 py-2.5 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring disabled:opacity-50" />
              <button @click="handleSend" :disabled="sending || !input.trim()"
                class="px-4 py-2.5 rounded-md bg-primary text-primary-foreground hover:bg-primary/90 transition-colors disabled:opacity-50">
                <svg v-if="sending" class="h-4 w-4 animate-spin" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10" fill="none" stroke="currentColor" stroke-width="4" stroke-dasharray="32" stroke-linecap="round"/></svg>
                <svg v-else xmlns="http://www.w3.org/2000/svg" class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 2L11 13M22 2l-7 20-4-9-9-4 20-7z"/></svg>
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
import { ref, computed, onMounted, nextTick, watch } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import ConversationList from "@/components/ConversationList.vue"
import { agentApi, memoryApi, planningApi } from "@/api/index.js"
import { useConversationStore } from "@/store/index.js"

const conv = useConversationStore()
const messages = ref([])
const input = ref("")
const sending = ref(false)
const loadingHistory = ref(true)
const convLoading = ref(true)
const hasProfile = ref(null)
const savingDraft = ref(false)
const extractLoading = ref(false)
const reportLoading = ref(false)
const finalizing = ref(false)
const dailyReviewActive = ref(false)
const dailyReportData = ref(null)
const messagesEnd = ref(null)
let nextId = 1

const hasPendingDraft = computed(() => messages.value.some(m => m.draft))

onMounted(async () => {
  if (!conv.currentId) conv.createNewConversation()
  await loadConversationList()
  await loadMessages()
})

watch(() => conv.currentId, () => { if (conv.currentId) loadMessages() })

async function loadConversationList() {
  convLoading.value = true
  try {
    const res = await memoryApi.getRecentConversations(20)
    if (res.data?.conversations) {
      conv.setConversations(res.data.conversations.map(c => ({
        id: c.conversation_id, title: c.messages?.[0]?.content?.slice(0, 20) || "新对话", date: c.created_at || new Date().toISOString(),
      })))
    }
  } catch { /* ignore */ }
  finally { convLoading.value = false }
}

async function loadMessages() {
  loadingHistory.value = true; nextId = 1; messages.value = []
  try {
    const profileRes = await memoryApi.getProfile()
    hasProfile.value = profileRes.code === 200 && profileRes.data !== null
    const res = await memoryApi.getRecentConversations(20)
    if (res.data?.conversations) {
      for (const convItem of res.data.conversations) {
        if (convItem.conversation_id === conv.currentId) {
          for (const msg of convItem.messages) messages.value.push({ id: nextId++, role: msg.role, content: msg.content })
          break
        }
      }
    }
    if (messages.value.length === 0) {
      if (!hasProfile.value) {
        messages.value.push({ id: nextId++, role: "assistant", content: "你好！我是你的 private agent ??\n\n看起来你还没有设定目标。你可以：\n- 一句话告诉我你的目标，我直接生成方案\n- 或者我提问你回答，我们一起完善规划\n\n试着告诉我你的想法吧！" })
      } else {
        messages.value.push({ id: nextId++, role: "assistant", content: "你好！我是你的 private agent ??\n今天有什么我可以帮助你的吗？" })
      }
    }
  } catch { messages.value.push({ id: nextId++, role: "assistant", content: "你好！我是你的 private agent ??\n今天有什么我可以帮助你的吗？" }); hasProfile.value = false }
  finally { loadingHistory.value = false; scrollToBottom() }
}

function scrollToBottom() { nextTick(() => messagesEnd.value?.scrollIntoView({ behavior: "smooth" })) }

async function handleSend() {
  const text = input.value.trim()
  if (!text || sending.value) return
  if (hasPendingDraft.value && (text === "确认" || text === "确认规划")) {
    try { await confirmPlan() } catch { /* ignore */ }
    input.value = ""; return
  }
  messages.value.push({ id: nextId++, role: "user", content: text })
  input.value = ""; sending.value = true
  try {
    const res = await agentApi.chat(text, conv.currentId || undefined)
    if (res.data?.conversation_id) conv.setCurrentId(res.data.conversation_id)
    if (res.data) {
      const reply = res.data.reply
      let planJson = null
      const tagMatch = reply.match(/\[SAVE_PLAN\][^\{]*(\{[\s\S]*?\})\s*\[\/SAVE_PLAN\]/)
      if (tagMatch) planJson = tagMatch[1]
      else {
        const openIdx = reply.indexOf("[SAVE_PLAN]")
        if (openIdx !== -1) {
          const afterTag = reply.substring(openIdx + "[SAVE_PLAN]".length)
          const braceStart = afterTag.indexOf("{")
          if (braceStart !== -1) {
            const braceEnd = afterTag.lastIndexOf("}")
            if (braceEnd > braceStart) planJson = afterTag.substring(braceStart, braceEnd + 1)
          }
        }
      }
      if (planJson) {
        try {
          const normalized = planJson.replace(/\n/g, "").replace(/\s+/g, " ").replace(/,(\s*[}\]])/g, "$1")
          const planData = JSON.parse(normalized)
          const cleanReply = reply.replace(/\[SAVE_PLAN\][\s\S]*?(\[\/SAVE_PLAN\]|$)/, "").trim() || "规划草案已生成，请查看下方卡片确认。"
          messages.value.push({ id: nextId++, role: "assistant", content: cleanReply, draft: planData })
        } catch { messages.value.push({ id: nextId++, role: "assistant", content: reply }) }
      } else {
        messages.value.push({ id: nextId++, role: "assistant", content: reply })
      }
      if (res.data.has_profile) hasProfile.value = true
      loadConversationList()
    }
  } catch {
    messages.value.push({ id: nextId++, role: "assistant", content: "网络连接失败，请检查网络后重试。" })
  }
  finally { sending.value = false; scrollToBottom() }
}

async function confirmPlan() {
  const draftMsg = messages.value.find(m => m.draft)
  if (!draftMsg) return
  savingDraft.value = true
  const draft = draftMsg.draft
  try {
    const checkRes = await agentApi.checkDraft({ phases: draft.phases })
    if (checkRes.data && !checkRes.data.complete) {
      messages.value.push({ id: nextId++, role: "assistant", content: "规划补充中，请稍候..." })
      return
    }
    if (!draft.goal || !draft.duration_weeks || !draft.daily_hours) {
      messages.value.push({ id: nextId++, role: "assistant", content: "?? 规划数据不完整，请重新确认。" })
      return
    }
    const res = await agentApi.generatePlan({
      goal: draft.goal, duration_weeks: draft.duration_weeks, daily_hours: draft.daily_hours, phases: draft.phases,
    })
    if (res.code === 200) {
      draftMsg.draft = null  // 清除卡片
      messages.value.push({ id: nextId++, role: "assistant", content: "? 规划已确认保存！可以在「我的规划」页面查看详情。\n\n个人档案已生成，可在个人中心查看和校正。" })
      hasProfile.value = true; loadConversationList()
    } else {
      messages.value.push({ id: nextId++, role: "assistant", content: "保存规划失败：" + (res.message || "请稍后再试") })
    }
  } catch { messages.value.push({ id: nextId++, role: "assistant", content: "网络错误，请稍后再试。" }) }
  finally { savingDraft.value = false; scrollToBottom() }
}

function adjustPlan(msg) {
  msg.draft = null  // 清除卡片
  messages.value.push({ id: nextId++, role: "assistant", content: "好的，你觉得哪里不合适？比如时间太多、阶段划分不合理，或者目标需要调整？" })
  scrollToBottom()
}

async function extractPlan() {
  if (!conv.currentId || extractLoading.value) return
  extractLoading.value = true
  try {
    const res = await agentApi.extractPlan(conv.currentId)
    if (res.code === 200 && res.data) {
      const data = res.data
      const draft = { goal: data.goal || "", duration_weeks: data.duration_weeks || 12, daily_hours: data.daily_hours || 3, phases: data.phases || [] }
      messages.value.push({ id: nextId++, role: "assistant", content: "已根据对话内容生成规划草案，请确认下方规划是否合适：", draft })
    } else {
      messages.value.push({ id: nextId++, role: "assistant", content: "提取规划失败：" + (res.message || "请稍后再试") })
    }
  } catch { messages.value.push({ id: nextId++, role: "assistant", content: "提取规划失败，请稍后再试。" }) }
  finally { extractLoading.value = false; scrollToBottom() }
}

async function dailyReport() {
  if (reportLoading.value) return
  reportLoading.value = true; dailyReviewActive.value = true
  try {
    const res = await agentApi.dailyReview()
    if (res.code === 200 && res.data) {
      dailyReportData.value = res.data
      messages.value.push({ id: nextId++, role: "assistant", content: res.data.reply || "已生成日报。" })
      if (res.data.plan_draft) {
        messages.value[messages.value.length - 1].draft = res.data.plan_draft
      }
    } else {
      messages.value.push({ id: nextId++, role: "assistant", content: "暂无今日报告数据。" })
      dailyReviewActive.value = false
    }
  } catch { messages.value.push({ id: nextId++, role: "assistant", content: "获取日报失败，请稍后再试。" }); dailyReviewActive.value = false }
  finally { reportLoading.value = false; scrollToBottom() }
}

async function finalizeDailyReport() {
  if (!dailyReportData.value || finalizing.value) return
  finalizing.value = true
  try {
    const res = await agentApi.finalizeDailyReview({ reply: dailyReportData.value.reply, json_data: dailyReportData.value.json_data })
    if (res.code === 200 && res.data?.saved) {
      messages.value.push({ id: nextId++, role: "assistant", content: "? 日报已保存！个人档案已更新。" })
      dailyReportData.value = null; dailyReviewActive.value = false
    }
  } catch { messages.value.push({ id: nextId++, role: "assistant", content: "保存日报失败，请稍后再试。" }) }
  finally { finalizing.value = false; scrollToBottom() }
}

function newConversation() { conv.createNewConversation(); messages.value = []; loadMessages() }
function selectConversation(id) { if (id !== conv.currentId) conv.setCurrentId(id) }
</script>

