<template>
  <header class="fixed top-0 left-0 right-0 h-12 bg-background border-b border-border flex items-center justify-between px-4 z-50">
    <!-- Logo & Sidebar Toggle -->
    <div class="flex items-center gap-2">
      <button @click="$emit('toggle-sidebar', !sidebarOpen)" class="p-1.5 rounded-md hover:bg-muted transition-colors"
        :title="sidebarOpen ? '隐藏侧边栏' : '显示侧边栏'">
        <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="3" y1="12" x2="21" y2="12"/><line x1="3" y1="6" x2="21" y2="6"/><line x1="3" y1="18" x2="21" y2="18"/></svg>
      </button>
      <router-link to="/" class="flex items-center gap-2">
        <!-- Sparkles icon -->
        <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <path d="M9.937 15.5A2 2 0 0 0 8.5 14.063l-6.135-1.582a.5.5 0 0 1 0-.962L8.5 9.936A2 2 0 0 0 9.937 8.5l1.582-6.135a.5.5 0 0 1 .963 0L14.063 8.5A2 2 0 0 0 15.5 9.937l6.135 1.581a.5.5 0 0 1 0 .964L15.5 14.063A2 2 0 0 0 14.063 15.5l-1.582 6.135a.5.5 0 0 1-.963 0z"/>
        </svg>
        <span class="font-semibold text-sm">Aethel</span>
        <span class="text-[11px] text-muted-foreground/60 ml-2">有记忆、会成长的 AI 学习伙伴</span>
      </router-link>
    </div>

    <!-- Right Actions -->
    <div class="flex items-center gap-2">
      <SettingsMenu />
    </div>
  </header>
</template>

<script setup>
import SettingsMenu from "./SettingsMenu.vue"
defineProps({ sidebarOpen: Boolean })
defineEmits(["toggle-sidebar"])
</script>
