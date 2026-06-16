<template>
  <div v-if="checking" class="flex min-h-screen items-center justify-center bg-gray-50">
    <svg class="h-8 w-8 animate-spin text-indigo-500" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32" stroke-linecap="round"/></svg>
  </div>
  <div v-else class="min-h-screen bg-background">
    <TopBar @toggle-sidebar="toggleSidebar" :sidebar-open="sidebarOpen" />
    <Sidebar :open="sidebarOpen" />
    <main :class="['pt-12 min-h-screen transition-all duration-300 ease-in-out', sidebarOpen ? 'ml-60' : 'ml-0']">
      <slot />
    </main>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from "vue"
import { useRouter } from "vue-router"
import { useAuthStore } from "@/store/index.js"
import TopBar from "./TopBar.vue"
import Sidebar from "./Sidebar.vue"

const router = useRouter()
const auth = useAuthStore()
const sidebarOpen = ref(true)
const checking = ref(true)

onMounted(() => {
  const token = localStorage.getItem("aethel_token")
  if (!token) { router.replace("/login") }
  else { checking.value = false }
})

function toggleSidebar(open) { sidebarOpen.value = open }
</script>
