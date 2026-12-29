<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import AuthPage from './components/auth/AuthPage.vue'
import WorkbenchPage from './components/workbench/WorkbenchPage.vue'
import { authApi } from './services/authApi'

const currentHash = ref(window.location.hash)
const authChecking = ref(true)
const showAuth = computed(() => currentHash.value === '#/auth')

function syncHash() {
  currentHash.value = window.location.hash
}

async function validateStoredSession() {
  const token = localStorage.getItem('tripmate_token') || sessionStorage.getItem('tripmate_token')
  if (!token) {
    if (!showAuth.value) window.location.hash = '#/auth'
    authChecking.value = false
    return
  }
  try {
    await authApi.me(token)
    if (showAuth.value) window.location.hash = '#/'
  } catch {
    localStorage.removeItem('tripmate_token')
    sessionStorage.removeItem('tripmate_token')
    window.location.hash = '#/auth'
  } finally {
    authChecking.value = false
  }
}

onMounted(() => {
  window.addEventListener('hashchange', syncHash)
  void validateStoredSession()
})
onBeforeUnmount(() => window.removeEventListener('hashchange', syncHash))
</script>

<template>
  <div v-if="authChecking" class="auth-loading">正在检查登录状态…</div>
  <WorkbenchPage v-else-if="!showAuth" />
  <AuthPage v-else />
</template>
