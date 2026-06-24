<script setup>
import { onMounted } from "vue"
import { useAuthStore } from "@/store/index.js"
import { useThemeStore } from "@/store/index.js"

const auth = useAuthStore()
const theme = useThemeStore()

onMounted(() => {
  auth.restoreSession()
  theme.initTheme()
})
</script>

<template></template>
