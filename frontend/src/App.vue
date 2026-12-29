<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import AuthPage from './components/auth/AuthPage.vue'
import WorkbenchPage from './components/workbench/WorkbenchPage.vue'

const currentHash = ref(window.location.hash)
const showAuth = computed(() => currentHash.value === '#/auth')

function syncHash() {
  currentHash.value = window.location.hash
}

onMounted(() => window.addEventListener('hashchange', syncHash))
onBeforeUnmount(() => window.removeEventListener('hashchange', syncHash))
</script>

<template>
  <WorkbenchPage v-if="!showAuth" />
  <AuthPage v-else />
</template>
