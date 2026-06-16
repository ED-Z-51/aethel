<template>
  <aside class="w-56 border-r border-border h-screen flex flex-col bg-card flex-shrink-0">
    <div class="p-4 border-b border-border">
      <router-link to="/" class="flex items-center gap-2">
        <span class="text-lg font-bold text-foreground">Aethel</span>
        <span class="text-[9px] text-muted-foreground hidden md:inline">有记忆、会成长的 AI 学习伙伴</span>
      </router-link>
    </div>
    <nav class="flex-1 overflow-y-auto p-3 space-y-1">
      <router-link v-for="item in navItems" :key="item.path" :to="item.path"
        class="flex items-center gap-3 px-3 py-2 rounded-md text-sm transition-colors"
        :class="$route.path === item.path ? 'bg-muted text-foreground font-medium' : 'text-muted-foreground hover:text-foreground hover:bg-muted/50'">
        <span v-html="item.icon" class="h-4 w-4 flex-shrink-0 [&amp;_svg]:h-4 [&amp;_svg]:w-4" />
        <span>{{ item.label }}</span>
      </router-link>

      <div class="pt-2 mt-2 border-t border-border">
        <div class="flex items-center justify-between px-3 py-1.5">
          <span class="text-[10px] font-medium text-muted-foreground uppercase tracking-wider">工具箱</span>
        </div>
        <router-link v-for="item in toolItems" :key="item.path" :to="item.path"
          class="flex items-center gap-3 px-3 py-2 rounded-md text-sm transition-colors"
          :class="$route.path === item.path ? 'bg-muted text-foreground font-medium' : 'text-muted-foreground hover:text-foreground hover:bg-muted/50'">
          <span v-html="item.icon" class="h-4 w-4 flex-shrink-0 [&amp;_svg]:h-4 [&amp;_svg]:w-4" />
          <span>{{ item.label }}</span>
        </router-link>
      </div>

      <div class="pt-2 mt-2 border-t border-border">
        <div class="flex items-center justify-between px-3 py-1.5 cursor-pointer" @click="toggleAgentList">
          <span class="text-[10px] font-medium text-muted-foreground uppercase tracking-wider">定制 Agent</span>
          <svg xmlns="http://www.w3.org/2000/svg" class="h-3 w-3 text-muted-foreground transition-transform" :class="{ 'rotate-90': showAgentList }" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="m9 18 6-6-6-6"/></svg>
        </div>
        <div v-if="showAgentList && agentList.length > 0" class="space-y-0.5 ml-2">
          <router-link v-for="agent in agentList" :key="agent.id" :to="'/agents/' + agent.id"
            class="flex items-center gap-2 px-3 py-1.5 rounded-md text-xs transition-colors"
            :class="$route.path === '/agents/' + agent.id ? 'bg-muted text-foreground font-medium' : 'text-muted-foreground hover:text-foreground hover:bg-muted/50'">
            <span class="w-1.5 h-1.5 rounded-full" :class="agent.linkedToMainGoal ? 'bg-emerald-500' : 'bg-muted-foreground'" />
            <span class="truncate">{{ agent.name }}</span>
          </router-link>
        </div>
        <router-link to="/agents"
          class="flex items-center gap-3 px-3 py-2 rounded-md text-sm transition-colors text-muted-foreground hover:text-foreground hover:bg-muted/50"
          :class="$route.path === '/agents' ? 'bg-muted text-foreground font-medium' : ''">
          <svg xmlns="http://www.w3.org/2000/svg" class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>
          <span>创建 Agent</span>
        </router-link>
      </div>

      <div class="pt-2 mt-2 border-t border-border">
        <router-link to="/profile"
          class="flex items-center gap-3 px-3 py-2 rounded-md text-sm transition-colors text-muted-foreground hover:text-foreground hover:bg-muted/50"
          :class="$route.path === '/profile' ? 'bg-muted text-foreground font-medium' : ''">
          <svg xmlns="http://www.w3.org/2000/svg" class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
          <span>个人中心</span>
        </router-link>
      </div>
    </nav>
    <div class="p-3 border-t border-border">
      <router-link to="/settings" class="flex items-center gap-3 px-3 py-2 rounded-md text-sm transition-colors text-muted-foreground hover:text-foreground hover:bg-muted/50">
        <svg xmlns="http://www.w3.org/2000/svg" class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M12 1v2M12 21v2M4.22 4.22l1.42 1.42M18.36 18.36l1.42 1.42M1 12h2M21 12h2M4.22 19.78l1.42-1.42M18.36 5.64l1.42-1.42"/></svg>
        <span>设置</span>
      </router-link>
    </div>
  </aside>
</template>

<script setup>
import { ref, onMounted } from "vue"
import { agentsApi } from "@/api/index.js"

const showAgentList = ref(false)
const agentList = ref([])

const navItems = [
  { path: "/", label: "首页", icon: "<svg xmlns=\"http://www.w3.org/2000/svg\" class=\"h-4 w-4\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><path d=\"m3 9 9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z\"/><polyline points=\"9 22 9 12 15 12 15 22\"/></svg>" },
  { path: "/chat", label: "private agent", icon: "<svg xmlns=\"http://www.w3.org/2000/svg\" class=\"h-4 w-4\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><path d=\"M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z\"/></svg>" },
  { path: "/reports", label: "数据报告", icon: "<svg xmlns=\"http://www.w3.org/2000/svg\" class=\"h-4 w-4\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><path d=\"M4 22h16a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2H8a2 2 0 0 0-2 2v16a2 2 0 0 1-2 2Zm0 0a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2h2\"/><path d=\"M18 14h-6\"/><path d=\"M14 10h-2\"/><path d=\"M18 18h-4\"/></svg>" },
  { path: "/planning", label: "我的规划", icon: "<svg xmlns=\"http://www.w3.org/2000/svg\" class=\"h-4 w-4\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><path d=\"M4 22h16a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2H8a2 2 0 0 0-2 2v16a2 2 0 0 1-2 2Zm0 0a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2h2\"/><path d=\"M18 14h-6\"/><path d=\"M14 10h-2\"/><path d=\"M18 18h-4\"/></svg>" },
]

const toolItems = [
  { path: "/timer", label: "番茄钟", icon: "<svg xmlns=\"http://www.w3.org/2000/svg\" class=\"h-4 w-4\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><circle cx=\"12\" cy=\"12\" r=\"10\"/><polyline points=\"12 6 12 12 16 14\"/></svg>" },
  { path: "/todos", label: "待办清单", icon: "<svg xmlns=\"http://www.w3.org/2000/svg\" class=\"h-4 w-4\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><path d=\"M9 11l3 3L22 4\"/><path d=\"M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11\"/></svg>" },
  { path: "/calendar", label: "日历", icon: "<svg xmlns=\"http://www.w3.org/2000/svg\" class=\"h-4 w-4\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><rect x=\"3\" y=\"4\" width=\"18\" height=\"18\" rx=\"2\" ry=\"2\"/><line x1=\"16\" y1=\"2\" x2=\"16\" y2=\"6\"/><line x1=\"8\" y1=\"2\" x2=\"8\" y2=\"6\"/><line x1=\"3\" y1=\"10\" x2=\"21\" y2=\"10\"/></svg>" },
  { path: "/tools", label: "工具总览", icon: "<svg xmlns=\"http://www.w3.org/2000/svg\" class=\"h-4 w-4\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><path d=\"M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z\"/></svg>" },
]

function toggleAgentList() { showAgentList.value = !showAgentList.value }

onMounted(async () => {
  try {
    const res = await agentsApi.list()
    if (res.code === 200 && res.data?.agents) agentList.value = res.data.agents
  } catch { /* ignore */ }
})
</script>
