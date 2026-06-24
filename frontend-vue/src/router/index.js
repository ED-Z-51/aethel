import { createRouter, createWebHistory } from "vue-router"

const routes = [
  { path: "/", name: "dashboard", component: () => import("@/views/Dashboard.vue"), meta: { requiresAuth: true } },
  { path: "/chat", name: "chat", component: () => import("@/views/Chat.vue"), meta: { requiresAuth: true } },
  { path: "/planning", name: "planning", component: () => import("@/views/Planning.vue"), meta: { requiresAuth: true } },
  { path: "/calendar", name: "calendar", component: () => import("@/views/Calendar.vue"), meta: { requiresAuth: true } },
  { path: "/timer", name: "timer", component: () => import("@/views/Timer.vue"), meta: { requiresAuth: true } },
  { path: "/todos", name: "todos", component: () => import("@/views/Todos.vue"), meta: { requiresAuth: true } },
  { path: "/agents", name: "agents", component: () => import("@/views/Agents.vue"), meta: { requiresAuth: true } },
  { path: "/agents/:agentId", name: "agent-chat", component: () => import("@/views/AgentChat.vue"), meta: { requiresAuth: true } },
  { path: "/reports", name: "reports", component: () => import("@/views/Reports.vue"), meta: { requiresAuth: true } },
  { path: "/profile", name: "profile", component: () => import("@/views/Profile.vue"), meta: { requiresAuth: true } },
  { path: "/settings", name: "settings", component: () => import("@/views/Settings.vue"), meta: { requiresAuth: true } },
  { path: "/tools", name: "tools", component: () => import("@/views/Tools.vue"), meta: { requiresAuth: true } },
  { path: "/login", name: "login", component: () => import("@/views/Login.vue") },
  { path: "/register", name: "register", component: () => import("@/views/Register.vue") },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to, from, next) => {
  const token = localStorage.getItem("aethel_token")
  if (to.meta.requiresAuth && !token) {
    next("/login")
  } else {
    next()
  }
})

export default router
