<template>
  <AppLayout>
    <div class="p-6 max-w-3xl mx-auto">
      <h1 class="text-xl font-bold mb-6">工具总览</h1>
      <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <router-link v-for="tool in tools" :key="tool.path" :to="tool.path"
          class="p-5 border border-border rounded-lg bg-card hover:bg-muted/50 transition-colors">
          <div class="flex items-center gap-3 mb-2">
            <span class="p-2 rounded-md bg-primary/10" v-html="tool.icon"></span>
            <h3 class="font-medium">{{ tool.name }}</h3>
          </div>
          <p class="text-xs text-muted-foreground">{{ tool.desc }}</p>
        </router-link>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import AppLayout from "@/components/AppLayout.vue"
const tools = [
  { path: "/chat", name: "Private Agent", desc: "与AI规划助手对话，生成和管理学习规划", icon: "<svg xmlns=\"http://www.w3.org/2000/svg\" class=\"h-5 w-5 text-primary\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><path d=\"M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z\"/></svg>" },
  { path: "/planning", name: "我的规划", desc: "查看学习阶段、目标和重要节点", icon: "<svg xmlns=\"http://www.w3.org/2000/svg\" class=\"h-5 w-5 text-primary\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><path d=\"M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z\"/><polyline points=\"14 2 14 8 20 8\"/></svg>" },
  { path: "/timer", name: "番茄钟", desc: "专注计时器，帮助提高学习效率", icon: "<svg xmlns=\"http://www.w3.org/2000/svg\" class=\"h-5 w-5 text-primary\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><circle cx=\"12\" cy=\"12\" r=\"10\"/><polyline points=\"12 6 12 12 16 14\"/></svg>" },
  { path: "/todos", name: "待办清单", desc: "管理每日任务，追踪完成进度", icon: "<svg xmlns=\"http://www.w3.org/2000/svg\" class=\"h-5 w-5 text-primary\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><path d=\"M9 11l3 3L22 4\"/><path d=\"M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11\"/></svg>" },
  { path: "/calendar", name: "日历", desc: "查看阶段任务和里程碑日期", icon: "<svg xmlns=\"http://www.w3.org/2000/svg\" class=\"h-5 w-5 text-primary\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><rect x=\"3\" y=\"4\" width=\"18\" height=\"18\" rx=\"2\" ry=\"2\"/><line x1=\"16\" y1=\"2\" x2=\"16\" y2=\"6\"/><line x1=\"8\" y1=\"2\" x2=\"8\" y2=\"6\"/><line x1=\"3\" y1=\"10\" x2=\"21\" y2=\"10\"/></svg>" },
  { path: "/reports", name: "数据报告", desc: "查看日报、周报和 AI 洞察", icon: "<svg xmlns=\"http://www.w3.org/2000/svg\" class=\"h-5 w-5 text-primary\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><path d=\"M4 22h16a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2H8a2 2 0 0 0-2 2v16a2 2 0 0 1-2 2Zm0 0a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2h2\"/></svg>" },
  { path: "/agents", name: "定制 Agent", desc: "创建和管理个性化的 AI 助手", icon: "<svg xmlns=\"http://www.w3.org/2000/svg\" class=\"h-5 w-5 text-primary\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"><path d=\"M12 5v14M5 12h14\"/></svg>" },
]
</script>
