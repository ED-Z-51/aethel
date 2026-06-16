<template>
  <div class="absolute right-4 top-[10vh] z-50 flex flex-col items-end gap-2">
    <!-- 胶囊按钮组 -->
    <div class="flex items-center gap-1 bg-background border border-border rounded-full px-2 py-1.5 shadow-sm">
      <button @click="conv.createNewConversation(); $emit('new')" class="p-1.5 rounded-full hover:bg-muted transition-colors" title="新对话">
        <svg xmlns="http://www.w3.org/2000/svg" class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>
      </button>
      <button @click="conv.togglePanel()" class="p-1.5 rounded-full hover:bg-muted transition-colors" title="对话列表">
        <svg xmlns="http://www.w3.org/2000/svg" class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2"/><path d="M9 3v18"/></svg>
      </button>
    </div>

    <!-- 展开面板 -->
    <Transition name="fade">
      <div v-if="conv.panelOpen" class="w-72 bg-card border border-border rounded-xl shadow-lg overflow-hidden" style="max-height: 80vh;">
        <div class="flex items-center justify-between p-3 border-b border-border">
          <span class="text-sm font-medium">对话历史</span>
          <button @click="conv.setPanelOpen(false)" class="p-1 rounded-md hover:bg-muted transition-colors">
            <svg xmlns="http://www.w3.org/2000/svg" class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6 6 18M6 6l12 12"/></svg>
          </button>
        </div>
        <div class="overflow-y-auto" style="max-height: calc(80vh - 48px);">
          <div v-if="loading" class="p-4 text-center text-xs text-muted-foreground">加载中...</div>
          <div v-else-if="conv.conversations.length === 0" class="p-4 text-center text-xs text-muted-foreground">暂无对话</div>
          <button v-for="item in conv.conversations" :key="item.id" @click="$emit('select', item.id); conv.setPanelOpen(false)"
            class="w-full text-left px-3 py-2.5 hover:bg-muted transition-colors border-b border-border/50 last:border-0"
            :class="{ 'bg-muted/70': item.id === conv.currentId }">
            <p class="text-sm truncate">{{ item.title }}</p>
            <p class="text-[10px] text-muted-foreground mt-0.5">{{ formatDate(item.date) }}</p>
          </button>
        </div>
      </div>
    </Transition>
  </div>
</template>

<script setup>
import { useConversationStore } from "@/store/index.js"

const props = defineProps({ loading: Boolean })
const emit = defineEmits(["select", "new"])
const conv = useConversationStore()

function formatDate(dateStr) {
  try {
    const d = new Date(dateStr)
    const now = new Date()
    if (d.toDateString() === now.toDateString()) return "今天"
    const yest = new Date(now); yest.setDate(yest.getDate() - 1)
    if (d.toDateString() === yest.toDateString()) return "昨天"
    return d.toLocaleDateString("zh-CN", { month: "short", day: "numeric" })
  } catch { return "" }
}
</script>

<style scoped>
.fade-enter-active, .fade-leave-active { transition: opacity 0.15s ease; }
.fade-enter-from, .fade-leave-to { opacity: 0; }
</style>
