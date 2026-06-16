<template>
  <div class="flex h-screen overflow-hidden bg-background">
    <Sidebar />
    <div class="flex-1 flex flex-col overflow-hidden">
      <TopBar />
      <main class="flex-1 overflow-auto">
        <slot />
      </main>
    </div>
  </div>
</template>

<script setup>
import Sidebar from "./Sidebar.vue"
import TopBar from "./TopBar.vue"
</script>
