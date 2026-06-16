import { defineStore } from "pinia"
import { authApi, setToken, clearToken, isAuthenticated } from "@/api/index.js"

export const useThemeStore = defineStore("theme", {
  state: () => ({ theme: localStorage.getItem("aethel_theme") || "light" }),
  actions: {
    toggleTheme() {
      this.theme = this.theme === "light" ? "dark" : "light"
      localStorage.setItem("aethel_theme", this.theme)
      document.documentElement.classList.toggle("dark", this.theme === "dark")
    },
    initTheme() {
      document.documentElement.classList.toggle("dark", this.theme === "dark")
    },
  },
})

export const useAuthStore = defineStore("auth", {
  state: () => ({
    user: null,
    isLoggedIn: false,
  }),
  actions: {
    async login(username, password) {
      const res = await authApi.login(username, password)
      if (res.code === 200 && res.data) {
        setToken(res.data.token)
        const user = { userId: res.data.user.user_id, username: res.data.user.username }
        localStorage.setItem("aethel_user", JSON.stringify(user))
        this.user = user
        this.isLoggedIn = true
        return null
      }
      return res.message || "µÇÂ¼Ê§°Ü"
    },
    async register(username, password, email) {
      const res = await authApi.register(username, password, email)
      if (res.code === 200) return null
      return res.message || "×¢²áÊ§°Ü"
    },
    logout() {
      clearToken()
      this.user = null
      this.isLoggedIn = false
    },
    restoreSession() {
      if (isAuthenticated()) {
        try {
          const saved = localStorage.getItem("aethel_user")
          if (saved) {
            this.user = JSON.parse(saved)
            this.isLoggedIn = true
          }
        } catch {
          clearToken()
        }
      }
    },
  },
})

export const useConversationStore = defineStore("conversation", {
  state: () => ({
    conversations: [],
    currentId: localStorage.getItem("aethel_current_conv") || null,
    panelOpen: false,
  }),
  actions: {
    setPanelOpen(open) { this.panelOpen = open },
    togglePanel() { this.panelOpen = !this.panelOpen },
    setConversations(list) { this.conversations = list },
    setCurrentId(id) {
      localStorage.setItem("aethel_current_conv", id)
      this.currentId = id
    },
    createNewConversation() {
      const id = "conv_" + Date.now() + "_" + Math.random().toString(36).slice(2, 8)
      localStorage.setItem("aethel_current_conv", id)
      this.currentId = id
      return id
    },
  },
})
