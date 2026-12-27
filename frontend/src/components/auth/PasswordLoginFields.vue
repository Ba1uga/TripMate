<script setup lang="ts">
import AuthField from './AuthField.vue'
import { useAuthFlowContext } from '../../composables/authFlowContext'

const { password, visible, togglePassword, remember, keepSession, switchMode } = useAuthFlowContext()
</script>

<template>
  <div class="password-block">
    <AuthField
      id="password"
      v-model="password"
      label="密码"
      placeholder="密码"
      autocomplete="current-password"
      icon="lock"
      eye-key="password"
      :visible="visible.password"
      @toggle="togglePassword('password')"
    />
    <div class="inline-options">
      <label><input v-model="remember" id="remember" type="checkbox" /> 记住我</label>
      <a class="forgot" id="forgot" href="#reset" @click.prevent="switchMode('reset')">忘记密码？</a>
    </div>
    <label v-if="remember" class="checkline keep-login">
      <input v-model="keepSession" id="keepSession" type="checkbox" />
      <span>保持登录（30 天）</span>
    </label>
  </div>
</template>
