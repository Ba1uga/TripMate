<script setup lang="ts">
import { useAuthFlowContext } from '../../composables/authFlowContext'

const { mode, switchMode } = useAuthFlowContext()
</script>

<template>
  <nav class="tabs" id="tabs" aria-label="认证方式">
    <button
      type="button"
      data-mode="password"
      :class="{ active: mode === 'password' }"
      :aria-pressed="mode === 'password'"
      @click="switchMode('password')"
    >密码登录</button>
    <button
      type="button"
      data-mode="code"
      :class="{ active: mode === 'code' }"
      :aria-pressed="mode === 'code'"
      @click="switchMode('code')"
    >验证码登录</button>
  </nav>
</template>
