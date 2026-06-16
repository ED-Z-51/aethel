<template>
  <header class="h-12 border-b border-border flex items-center justify-between px-4 bg-background flex-shrink-0">
    <div class="flex items-center gap-3">
      <span class="text-sm font-medium">{{ pageTitle }}</span>
      <span class="text-[11px] text-muted-foreground hidden sm:inline">有记忆、会成长的 AI 学习伙伴</span>
    </div>
    <div class="flex items-center gap-2">
      <button @click="theme.toggleTheme()" class="p-1.5 rounded-md hover:bg-muted transition-colors" title="切换主题">
        <svg v-if="theme.theme === 'light'" xmlns="http://www.w3.org/2000/svg" class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z"/></svg>
        <svg v-else xmlns="http://www.w3.org/2000/svg" class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M6.34 17.66l-1.41 1.41M19.07 4.93l-1.41 1.41"/></svg>
      </button>
      <button @click="auth.logout(); $router.push('/login')" class="p-1.5 rounded-md hover:bg-muted transition-colors text-muted-foreground text-xs" title="退出登录">
        退出
      </button>
    </div>
  </header>
</template>

<script setup>
import { computed } from "vue"
import { useRoute } from "vue-router"
import { useThemeStore, useAuthStore } from "@/store/index.js"

const route = useRoute()
const theme = useThemeStore()
const auth = useAuthStore()

const pageTitle = computed(() => {
  const map = {
    "/": "首页", "/chat": "private agent", "/planning": "我的规划",
    "/profile": "个人中心", "/reports": "数据报告", "/calendar": "日历",
    "/timer": "番茄钟", "/todos": "待办清单", "/agents": "定制 Agent",
    "/settings": "设置", "/tools": "工具总览",
  }
  if (route.path.startsWith("/agents/")) return "定制 Agent"
  return map[route.path] || "Aethel"
})
</script>
