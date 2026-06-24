<template>
  <div class="absolute right-6 top-0 h-full flex flex-col items-end justify-start pt-[calc(10vh-50px)] z-50 pointer-events-none">
    <!-- 胶囊按钮组（未展开时显示） -->
    <div v-if="!conv.panelOpen" class="flex items-center gap-0.5 px-2 py-1.5 rounded-full border border-border bg-card shadow-sm pointer-events-auto">
      <button @click="$emit('new')" class="p-1.5 rounded-full text-muted-foreground hover:text-foreground hover:bg-muted transition-colors" title="新建对话">
        <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>
      </button>
      <button class="p-1.5 rounded-full text-muted-foreground hover:text-foreground hover:bg-muted transition-colors" title="搜索对话">
        <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><path d="m21 21-4.35-4.35"/></svg>
      </button>
      <button @click="conv.togglePanel()" class="p-1.5 rounded-full text-muted-foreground hover:text-foreground hover:bg-muted transition-colors" title="展开对话列表">
        <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2"/><path d="M9 3v18"/></svg>
      </button>
    </div>

    <!-- 展开面板 -->
    <div v-if="conv.panelOpen" class="absolute right-0 top-0 pt-[calc(10vh-50px)] pr-4 pointer-events-auto">
      <div class="rounded-xl border border-border bg-card shadow-md flex flex-col overflow-hidden" style="height:80vh;width:17rem">
        <div class="flex items-center justify-between px-4 py-3 border-b border-border flex-shrink-0">
          <span class="text-sm font-medium">对话历史</span>
          <button @click="conv.togglePanel()" class="p-1 rounded-md text-muted-foreground hover:text-foreground hover:bg-muted transition-colors">
            <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2"/><path d="M9 3v18"/></svg>
          </button>
        </div>
        <div class="px-4 py-2 flex-shrink-0">
          <div class="flex items-center gap-2 px-3 py-1.5 rounded-md bg-muted/50 text-muted-foreground text-xs">
            <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><path d="m21 21-4.35-4.35"/></svg><span>搜索对话</span>
          </div>
        </div>
        <div class="flex-1 overflow-y-auto px-2 py-1 space-y-0.5">
          <div v-if="loading" class="flex items-center justify-center py-8"><svg class="h-4 w-4 animate-spin text-muted-foreground" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32"/></svg></div>
          <p v-else-if="conv.conversations.length === 0" class="text-xs text-muted-foreground text-center py-8">暂无对话记录</p>
          <button v-for="c in conv.conversations" :key="c.id" @click="$emit('select',c.id);conv.setPanelOpen(false)"
            :class="['w-full text-left px-3 py-2 rounded-md text-sm transition-colors', conv.currentId===c.id ? 'bg-primary/10 text-primary' : 'text-muted-foreground hover:bg-muted hover:text-foreground']">
            <div class="flex items-start gap-2">
              <svg class="h-3.5 w-3.5 mt-0.5 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2"/><path d="M9 3v18"/></svg>
              <div class="min-w-0 flex-1"><p class="truncate text-xs">{{ c.title || "新对话" }}</p><p class="text-[10px] text-muted-foreground/60 mt-0.5">{{ fmtDate(c.date) }}</p></div>
            </div>
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { useConversationStore } from "@/store/index.js"

defineProps({ loading: Boolean })
const emit = defineEmits(["select", "new"])
const conv = useConversationStore()

function fmtDate(d) {
  try { const dt=new Date(d); const now=new Date(); const diff=Math.floor((now.getTime()-dt.getTime())/86400000); if(diff===0) return "今天"; if(diff===1) return "昨天"; if(diff<7) return diff+"天前"; return (dt.getMonth()+1)+"/"+dt.getDate() } catch { return d }
}
</script>
