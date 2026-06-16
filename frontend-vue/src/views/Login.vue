<template>
  <div class="min-h-screen flex items-center justify-center bg-muted/30">
    <div class="w-full max-w-sm p-8 bg-card rounded-xl border border-border shadow-lg">
      <h1 class="text-2xl font-bold text-center mb-2">Aethel</h1>
      <p class="text-sm text-muted-foreground text-center mb-6">登录你的账户</p>
      <form @submit.prevent="handleLogin" class="space-y-4">
        <div>
          <label class="text-sm font-medium">用户名</label>
          <input v-model="username" type="text" required placeholder="输入用户名"
            class="w-full mt-1 px-3 py-2 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring" />
        </div>
        <div>
          <label class="text-sm font-medium">密码</label>
          <input v-model="password" type="password" required placeholder="输入密码"
            class="w-full mt-1 px-3 py-2 rounded-md border border-input bg-background text-sm focus:outline-none focus:ring-2 focus:ring-ring" />
        </div>
        <p v-if="error" class="text-xs text-red-500">{{ error }}</p>
        <button type="submit" :disabled="loading"
          class="w-full py-2 rounded-md bg-primary text-primary-foreground text-sm hover:bg-primary/90 transition-colors disabled:opacity-50">
          {{ loading ? "登录中..." : "登录" }}
        </button>
      </form>
      <p class="text-sm text-center mt-4 text-muted-foreground">
        没有账户？<router-link to="/register" class="text-primary hover:underline">注册</router-link>
      </p>
    </div>
  </div>
</template>

<script setup>
import { ref } from "vue"
import { useRouter } from "vue-router"
import { useAuthStore } from "@/store/index.js"

const router = useRouter()
const auth = useAuthStore()
const username = ref("")
const password = ref("")
const error = ref("")
const loading = ref(false)

async function handleLogin() {
  loading.value = true; error.value = ""
  const err = await auth.login(username.value, password.value)
  loading.value = false
  if (err) error.value = err
  else router.push("/")
}
</script>
