<template>
  <aside
    :class="[
      'fixed left-0 top-12 bottom-0 bg-secondary/50 border-r border-border flex flex-col transition-all duration-300 ease-in-out z-40',
      open ? 'w-60' : 'w-0 overflow-hidden'
    ]"
  >
    <nav class="flex-1 px-2 pt-3 overflow-y-auto">
      <!-- 首页 -->
      <router-link to="/"
        :class="navClass('/', false)">
        <svg class="h-4 w-4 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="m3 9 9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/><polyline points="9 22 9 12 15 12 15 22"/></svg>
        <span class="whitespace-nowrap">首页</span>
      </router-link>

      <!-- private agent -->
      <router-link to="/chat"
        :class="navClass('/chat', false)">
        <svg class="h-4 w-4 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
        <span class="whitespace-nowrap">private agent</span>
      </router-link>

      <!-- 定制Agent -->
      <div class="group">
        <div class="flex items-center">
          <router-link to="/agents"
            :class="['flex items-center gap-3 px-3 py-2 rounded-md text-sm transition-colors flex-1 hover:bg-muted', isActive('/agents') ? 'bg-muted text-foreground' : 'text-muted-foreground']">
            <svg class="h-4 w-4 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
            <span class="whitespace-nowrap">定制Agent</span>
          </router-link>
          <button @click="agentsExpanded = !agentsExpanded"
            :class="['p-1.5 mr-1 rounded-md text-muted-foreground hover:bg-muted hover:text-foreground transition-all opacity-0 group-hover:opacity-100', agents.length > 0 ? '' : '']"
            :title="agentsExpanded ? '收起' : '展开'">
            <svg class="h-3.5 w-3.5 transition-transform" :class="agentsExpanded ? 'rotate-180' : ''" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="m6 9 6 6 6-6"/></svg>
          </button>
        </div>
        <div v-if="agentsExpanded && agents.length > 0" class="ml-6 space-y-0.5 mt-0.5 mb-1">
          <router-link v-for="agent in agents" :key="agent.agent_id" :to="'/agents/' + agent.agent_id"
            :class="['flex items-center gap-2 px-3 py-1.5 rounded-md text-xs transition-colors hover:bg-muted', isActive('/agents/' + agent.agent_id) ? 'bg-muted text-foreground font-medium' : 'text-muted-foreground']">
            <span class="w-1.5 h-1.5 rounded-full bg-primary/50 flex-shrink-0"></span>
            <span class="truncate">{{ agent.name }}</span>
          </router-link>
        </div>
        <div v-if="agentsExpanded && agents.length === 0" class="ml-8 py-1 text-[10px] text-muted-foreground/50 italic">
          暂无 Agent
        </div>
      </div>

      <!-- 番茄钟 -->
      <router-link to="/timer"
        :class="navClass('/timer', false)">
        <svg class="h-4 w-4 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
        <span class="whitespace-nowrap">番茄钟</span>
      </router-link>

      <!-- 待办清单 -->
      <router-link to="/todos"
        :class="navClass('/todos', false)">
        <svg class="h-4 w-4 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
        <span class="whitespace-nowrap">待办清单</span>
      </router-link>

      <!-- 日历 -->
      <router-link to="/calendar"
        :class="navClass('/calendar', false)">
        <svg class="h-4 w-4 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
        <span class="whitespace-nowrap">日历</span>
      </router-link>

      <!-- 我的规划 -->
      <router-link to="/planning"
        :class="navClass('/planning', false)">
        <svg class="h-4 w-4 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 22h16a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2H8a2 2 0 0 0-2 2v16a2 2 0 0 1-2 2Zm0 0a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2h2"/><path d="M18 14h-6"/><path d="M14 10h-2"/><path d="M18 18h-4"/></svg>
        <span class="whitespace-nowrap">我的规划</span>
      </router-link>

      <!-- 个人中心 -->
      <router-link to="/profile"
        :class="navClass('/profile', false)">
        <svg class="h-4 w-4 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
        <span class="whitespace-nowrap">个人中心</span>
      </router-link>
    </nav>

    <!-- 底部设置 -->
    <div class="p-3 border-t border-border">
      <router-link to="/settings"
        :class="['flex items-center gap-3 px-3 py-2 rounded-md text-sm transition-colors', isActive('/settings') ? 'bg-muted text-foreground' : 'text-muted-foreground hover:bg-muted']">
        <svg class="h-4 w-4 flex-shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M12 1v2M12 21v2M4.22 4.22l1.42 1.42M18.36 18.36l1.42 1.42M1 12h2M21 12h2M4.22 19.78l1.42-1.42M18.36 5.64l1.42-1.42"/></svg>
        <span class="whitespace-nowrap">设置</span>
      </router-link>
    </div>
  </aside>
</template>

<script setup>
import { ref, onMounted, watch } from "vue"
import { useRoute } from "vue-router"
import { agentsApi } from "@/api/index.js"

const props = defineProps({ open: Boolean })
const route = useRoute()
const agentsExpanded = ref(false)
const agents = ref([])

function isActive(path) {
  if (path === '/agents') return route.path === '/agents'
  return route.path.startsWith(path)
}

function navClass(path, isGroup) {
  const active = isActive(path)
  return [
    'flex items-center gap-3 px-3 py-2 rounded-md text-sm transition-colors',
    'hover:bg-muted',
    active ? 'bg-muted text-foreground' : 'text-muted-foreground'
  ]
}

watch(() => route.path, (path) => {
  if (path.startsWith("/agents/") && path !== "/agents") agentsExpanded.value = true
})

onMounted(async () => {
  try {
    const res = await agentsApi.list()
    if (res.code === 200 && res.data) agents.value = res.data.agents || []
  } catch { /* ignore */ }
})
</script>
