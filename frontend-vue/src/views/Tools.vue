<template>
  <AppLayout>
    <div class="p-6">
      <h1 class="text-xl font-semibold mb-2">执行工具箱</h1>
      <p class="text-sm text-muted-foreground mb-6">规划 Agent 的执行助手</p>
      <div class="grid grid-cols-3 gap-4">
        <router-link v-for="tool in tools" :key="tool.href" :to="tool.href"
          class="group p-5 rounded-lg border border-border bg-card hover:border-border/80 transition-all">
          <div class="p-2 rounded-md bg-muted w-fit mb-3" v-html="tool.iconHtml"></div>
          <h3 class="font-medium mb-1 group-hover:text-primary transition-colors">{{ tool.title }}</h3>
          <p class="text-sm text-muted-foreground">{{ tool.desc }}</p>
        </router-link>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import AppLayout from "@/components/AppLayout.vue"
const tools = [
  { href: "/timer", title: "番茄钟", desc: "专注计时，自动记录学习数据",
    iconHtml: '<svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>' },
  { href: "/todos", title: "待办清单", desc: "与规划联动，自动同步每日任务",
    iconHtml: '<svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>' },
  { href: "/calendar", title: "同步日历", desc: "时间块视图，关键节点高亮",
    iconHtml: '<svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>' },
]
</script>
