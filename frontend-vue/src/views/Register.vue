<template>
  <!-- 注册成功 -->
  <div v-if="success" class="flex min-h-screen items-center justify-center bg-gradient-to-br from-gray-50 to-gray-100 px-4">
    <div class="w-full max-w-md text-center">
      <div class="mx-auto mb-4 flex h-16 w-16 items-center justify-center rounded-2xl bg-green-100">
        <svg xmlns="http://www.w3.org/2000/svg" class="h-8 w-8 text-green-600" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
      </div>
      <h2 class="text-xl font-semibold text-gray-900">注册成功！</h2>
      <p class="mt-2 text-sm text-gray-500">正在跳转到登录页...</p>
    </div>
  </div>

  <!-- 注册表单 -->
  <div v-else class="flex min-h-screen items-center justify-center bg-gradient-to-br from-gray-50 to-gray-100 px-4">
    <div class="w-full max-w-md">
      <!-- Logo -->
      <div class="mb-8 text-center">
        <div class="mx-auto mb-4 flex h-16 w-16 items-center justify-center rounded-2xl bg-gradient-to-br from-indigo-500 to-purple-600 shadow-lg">
          <svg class="h-8 w-8 text-white" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9.937 15.5A2 2 0 0 0 8.5 14.063l-6.135-1.582a.5.5 0 0 1 0-.962L8.5 9.936A2 2 0 0 0 9.937 8.5l1.582-6.135a.5.5 0 0 1 .963 0L14.063 8.5A2 2 0 0 0 15.5 9.937l6.135 1.581a.5.5 0 0 1 0 .964L15.5 14.063A2 2 0 0 0 14.063 15.5l-1.582 6.135a.5.5 0 0 1-.963 0z"/></svg>
        </div>
        <h1 class="text-2xl font-bold text-gray-900">创建账号</h1>
        <p class="mt-1 text-sm text-gray-500">加入以太伙伴，开启智能成长之旅</p>
      </div>

      <!-- 注册卡片 -->
      <div class="rounded-2xl bg-white p-8 shadow-xl shadow-gray-200/50">
        <h2 class="mb-6 text-xl font-semibold text-gray-900">注册</h2>

        <form @submit.prevent="handleRegister" class="space-y-5">
          <!-- 用户名 -->
          <div>
            <label for="username" class="mb-1.5 block text-sm font-medium text-gray-700">用户名 <span class="text-red-500">*</span></label>
            <input id="username" v-model="username" type="text" placeholder="3-20个字符"
              class="block w-full rounded-xl border border-gray-200 bg-gray-50 px-4 py-2.5 text-sm text-gray-900 placeholder-gray-400 outline-none transition-colors focus:border-indigo-400 focus:bg-white focus:ring-2 focus:ring-indigo-100"
              autocomplete="username" />
          </div>

          <!-- 邮箱 -->
          <div>
            <label for="email" class="mb-1.5 block text-sm font-medium text-gray-700">邮箱 <span class="text-gray-400">（选填）</span></label>
            <input id="email" v-model="email" type="email" placeholder="example@email.com"
              class="block w-full rounded-xl border border-gray-200 bg-gray-50 px-4 py-2.5 text-sm text-gray-900 placeholder-gray-400 outline-none transition-colors focus:border-indigo-400 focus:bg-white focus:ring-2 focus:ring-indigo-100"
              autocomplete="email" />
          </div>

          <!-- 密码 -->
          <div>
            <label for="password" class="mb-1.5 block text-sm font-medium text-gray-700">密码 <span class="text-red-500">*</span></label>
            <div class="relative">
              <input id="password" v-model="password" :type="showPassword ? 'text' : 'password'" placeholder="至少6个字符"
                class="block w-full rounded-xl border border-gray-200 bg-gray-50 px-4 py-2.5 pr-10 text-sm text-gray-900 placeholder-gray-400 outline-none transition-colors focus:border-indigo-400 focus:bg-white focus:ring-2 focus:ring-indigo-100"
                autocomplete="new-password" />
              <button type="button" @click="showPassword = !showPassword"
                class="absolute right-3 top-1/2 -translate-y-1/2 text-gray-400 hover:text-gray-600">
                <svg v-if="showPassword" xmlns="http://www.w3.org/2000/svg" class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19m-6.72-1.07a3 3 0 1 1-4.24-4.24"/><line x1="1" y1="1" x2="23" y2="23"/></svg>
                <svg v-else xmlns="http://www.w3.org/2000/svg" class="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
              </button>
            </div>
          </div>

          <!-- 确认密码 -->
          <div>
            <label for="confirmPassword" class="mb-1.5 block text-sm font-medium text-gray-700">确认密码 <span class="text-red-500">*</span></label>
            <input id="confirmPassword" v-model="confirmPassword" type="password" placeholder="再次输入密码"
              class="block w-full rounded-xl border border-gray-200 bg-gray-50 px-4 py-2.5 text-sm text-gray-900 placeholder-gray-400 outline-none transition-colors focus:border-indigo-400 focus:bg-white focus:ring-2 focus:ring-indigo-100"
              autocomplete="new-password" />
          </div>

          <!-- 错误提示 -->
          <div v-if="error" class="rounded-xl bg-red-50 px-4 py-3 text-sm text-red-600">{{ error }}</div>

          <!-- 提交按钮 -->
          <button type="submit" :disabled="loading"
            class="flex w-full items-center justify-center rounded-xl bg-gradient-to-r from-indigo-500 to-purple-600 px-4 py-2.5 text-sm font-medium text-white shadow-lg shadow-indigo-200 transition-all hover:from-indigo-600 hover:to-purple-700 disabled:cursor-not-allowed disabled:opacity-60">
            <svg v-if="loading" class="mr-2 h-4 w-4 animate-spin" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" stroke-dasharray="32" stroke-linecap="round"/></svg>
            {{ loading ? "注册中..." : "注册" }}
          </button>
        </form>

        <!-- 登录链接 -->
        <p class="mt-6 text-center text-sm text-gray-500">
          已有账号？<router-link to="/login" class="font-medium text-indigo-600 hover:text-indigo-500">立即登录</router-link>
        </p>
      </div>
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
const confirmPassword = ref("")
const email = ref("")
const showPassword = ref(false)
const error = ref(null)
const loading = ref(false)
const success = ref(false)

async function handleRegister() {
  error.value = null
  if (!username.value.trim() || !password.value.trim()) {
    error.value = "用户名和密码为必填项"; return
  }
  if (username.value.trim().length < 3) { error.value = "用户名至少3个字符"; return }
  if (password.value.length < 6) { error.value = "密码至少6个字符"; return }
  if (password.value !== confirmPassword.value) { error.value = "两次密码输入不一致"; return }

  loading.value = true
  const err = await auth.register(username.value, password.value, email.value || undefined)
  loading.value = false
  if (err) error.value = err
  else {
    success.value = true
    setTimeout(() => router.push("/login"), 1500)
  }
}
</script>
