<template>
  <AppLayout>
    <div class="p-6 max-w-2xl mx-auto space-y-6">
      <div class="flex items-center justify-between">
        <h1 class="text-xl font-bold">待办清单</h1>
        <button @click="showCreate = true" class="px-3 py-1.5 rounded-md bg-primary text-primary-foreground text-xs hover:bg-primary/90">+ 新建</button>
      </div>
      <div v-if="loading" class="text-center text-sm text-muted-foreground py-10">加载中...</div>
      <div v-else class="space-y-1">
        <div v-for="t in todoList" :key="t.todo_id" class="flex items-center gap-3 px-4 py-2.5 rounded-lg border border-border bg-card hover:bg-muted/50 transition-colors">
          <input type="checkbox" :checked="t.status === 'completed'" @change="handleToggle(t)" class="rounded" />
          <span class="flex-1 text-sm" :class="t.status === 'completed' ? 'line-through text-muted-foreground' : ''">{{ t.title }}</span>
          <span v-if="t.source" class="text-[10px] px-1.5 py-0.5 rounded-full"
            :class="t.source === 'daily_recurring' ? 'bg-blue-50 text-blue-600' : 'bg-muted text-muted-foreground'">
            {{ t.source === "daily_recurring" ? "每日" : t.source === "planning" ? "规划" : "手动" }}
          </span>
          <span v-if="t.due_date" class="text-[10px] text-muted-foreground">{{ t.due_date.slice(5) }}</span>
          <button @click="handleDelete(t)" class="p-1 rounded hover:bg-red-50 text-muted-foreground hover:text-red-500 transition-colors">
            <svg xmlns="http://www.w3.org/2000/svg" class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 6h18M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
          </button>
        </div>
        <p v-if="!loading && todoList.length === 0" class="text-center text-sm text-muted-foreground py-10">暂无待办</p>
      </div>
      <!-- 新建弹窗 -->
      <div v-if="showCreate" class="fixed inset-0 z-50 bg-black/30 flex items-center justify-center" @click.self="showCreate = false">
        <div class="bg-card border border-border rounded-xl p-6 w-full max-w-sm mx-4 space-y-4">
          <h3 class="font-medium">新建待办</h3>
          <div>
            <label class="text-xs text-muted-foreground">标题</label>
            <input v-model="newTitle" placeholder="任务标题"
              class="w-full mt-1 px-3 py-2 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring" />
          </div>
          <div>
            <label class="text-xs text-muted-foreground">日期</label>
            <input v-model="newDueDate" type="date"
              class="w-full mt-1 px-3 py-2 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring" />
          </div>
          <div class="flex gap-2">
            <button @click="handleCreate" :disabled="!newTitle"
              class="flex-1 py-2 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 disabled:opacity-50">
              创建
            </button>
            <button @click="showCreate = false; newTitle = ''; newDueDate = ''" class="px-4 py-2 rounded-md border border-border text-sm hover:bg-muted">取消</button>
          </div>
        </div>
      </div>
    </div>
  </AppLayout>
</template>

<script setup>
import { ref, onMounted } from "vue"
import AppLayout from "@/components/AppLayout.vue"
import { todoApi } from "@/api/index.js"
import { getLocalDateStr } from "@/utils/helpers.js"

const todoList = ref([]); const loading = ref(true)
const showCreate = ref(false); const newTitle = ref(""); const newDueDate = ref(getLocalDateStr())

onMounted(loadTodos)

async function loadTodos() {
  loading.value = true
  try { const res = await todoApi.list(); if (res.code === 200 && res.data?.todos) todoList.value = res.data.todos }
  catch { /* ignore */ }
  finally { loading.value = false }
}

async function handleToggle(t) {
  try { await todoApi.complete(t.todo_id); await loadTodos() } catch { /* ignore */ }
}

async function handleDelete(t) {
  if (t.source === "daily_recurring") {
    if (!confirm("忽略当天的每日任务？")) return
  }
  try { await todoApi.delete(t.todo_id); await loadTodos() } catch { /* ignore */ }
}

async function handleCreate() {
  if (!newTitle.value) return
  try {
    await todoApi.create({ title: newTitle.value, due_date: newDueDate.value || undefined })
    showCreate.value = false; newTitle.value = ""; newDueDate.value = getLocalDateStr()
    await loadTodos()
  } catch { /* ignore */ }
}
</script>
