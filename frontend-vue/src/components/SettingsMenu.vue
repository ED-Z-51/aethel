<template>
  <div class="relative" ref="menuRef">
    <button @click="toggleMenu" class="p-1.5 rounded-md hover:bg-muted transition-colors" title="更多选项">
      <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="1"/><circle cx="12" cy="5" r="1"/><circle cx="12" cy="19" r="1"/></svg>
    </button>

    <div v-if="showMenu" class="absolute right-0 top-10 w-48 bg-popover border border-border rounded-lg shadow-lg z-50">
      <div class="p-1">
        <router-link to="/settings" @click="showMenu = false"
          class="flex items-center gap-2 px-3 py-2 rounded-md text-sm hover:bg-muted transition-colors text-foreground">
          <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M12 1v2M12 21v2M4.22 4.22l1.42 1.42M18.36 18.36l1.42 1.42M1 12h2M21 12h2M4.22 19.78l1.42-1.42M18.36 5.64l1.42-1.42"/></svg>
          <span>设置</span>
        </router-link>
        <router-link to="/settings" @click="showMenu = false"
          class="flex items-center gap-2 px-3 py-2 rounded-md text-sm hover:bg-muted transition-colors text-foreground">
          <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
          <span>账户设置</span>
        </router-link>
        <div class="h-px bg-border my-1"></div>
        <button @click="handleLogout"
          class="flex items-center gap-2 px-3 py-2 rounded-md text-sm hover:bg-muted transition-colors text-destructive w-full text-left">
          <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><polyline points="16 17 21 12 16 7"/><line x1="21" y1="12" x2="9" y2="12"/></svg>
          <span>退出登录</span>
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from "vue"
import { useRouter } from "vue-router"
import { useAuthStore } from "@/store/index.js"

const router = useRouter()
const auth = useAuthStore()
const showMenu = ref(false)
const menuRef = ref(null)

function toggleMenu() { showMenu.value = !showMenu.value }

function handleLogout() {
  showMenu.value = false
  auth.logout()
  router.replace("/login")
}

function handleClickOutside(e) {
  if (menuRef.value && !menuRef.value.contains(e.target)) showMenu.value = false
}
onMounted(() => document.addEventListener("mousedown", handleClickOutside))
onUnmounted(() => document.removeEventListener("mousedown", handleClickOutside))
</script>
