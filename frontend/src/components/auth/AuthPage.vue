<script setup lang="ts">
import { provide } from 'vue'
import { authFlowKey } from '../../composables/authFlowContext'
import { useAuthFlow } from '../../composables/useAuthFlow'
import AuthBrandPanel from './AuthBrandPanel.vue'
import AuthForm from './AuthForm.vue'

const flow = useAuthFlow()
provide(authFlowKey, flow)
</script>

<template>
  <div class="backdrop" aria-hidden="true"></div>
  <main class="auth-shell">
    <AuthBrandPanel />
    <section class="form-side">
      <AuthForm />
    </section>
  </main>
</template>
