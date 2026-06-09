import { create } from "zustand"
import { authApi, setToken, clearToken, isAuthenticated } from "./api"

// ========== 主题 Store ==========

interface ThemeStore {
  theme: "light" | "dark"
  setTheme: (theme: "light" | "dark") => void
  toggleTheme: () => void
}

export const useThemeStore = create<ThemeStore>((set) => ({
  theme: "light",
  setTheme: (theme) => set({ theme }),
  toggleTheme: () => set((state) => ({ theme: state.theme === "light" ? "dark" : "light" })),
}))

// ========== 用户认证 Store ==========

interface User {
  userId: string
  username: string
}

interface AuthStore {
  user: User | null
  isLoggedIn: boolean
  login: (username: string, password: string) => Promise<string | null>
  register: (username: string, password: string, email?: string) => Promise<string | null>
  logout: () => void
  restoreSession: () => void
}

export const useAuthStore = create<AuthStore>((set) => ({
  user: null,
  isLoggedIn: false,

  login: async (username: string, password: string) => {
    const res = await authApi.login(username, password)
    if (res.code === 200 && res.data) {
      setToken(res.data.token)
      const user = { userId: res.data.user.user_id, username: res.data.user.username }
      localStorage.setItem("aethel_user", JSON.stringify(user))
      set({ user, isLoggedIn: true })
      return null
    }
    return res.message || "登录失败"
  },

  register: async (username: string, password: string, email?: string) => {
    const res = await authApi.register(username, password, email)
    if (res.code === 200) {
      return null
    }
    return res.message || "注册失败"
  },

  logout: () => {
    clearToken()
    set({ user: null, isLoggedIn: false })
  },

  restoreSession: () => {
    if (isAuthenticated()) {
      try {
        const saved = localStorage.getItem("aethel_user")
        if (saved) {
          const user = JSON.parse(saved) as User
          set({ user, isLoggedIn: true })
        }
      } catch {
        clearToken()
      }
    }
  },
}))

// ========== 对话 Store ==========

export interface ConversationItem {
  id: string
  title: string
  date: string
}

interface ConversationStore {
  conversations: ConversationItem[]
  currentId: string | null
  panelOpen: boolean
  setPanelOpen: (open: boolean) => void
  togglePanel: () => void
  setConversations: (list: ConversationItem[]) => void
  setCurrentId: (id: string) => void
  createNewConversation: () => string
}

export const useConversationStore = create<ConversationStore>((set, get) => ({
  conversations: [],
  currentId: null,
  panelOpen: false,

  setPanelOpen: (open) => set({ panelOpen: open }),
  togglePanel: () => set((s) => ({ panelOpen: !s.panelOpen })),

  setConversations: (list) => set({ conversations: list }),

  setCurrentId: (id) => {
    localStorage.setItem("aethel_current_conv", id)
    set({ currentId: id })
  },

  createNewConversation: () => {
    const id = "conv_" + Date.now() + "_" + Math.random().toString(36).slice(2, 8)
    localStorage.setItem("aethel_current_conv", id)
    set({ currentId: id })
    return id
  },
}))