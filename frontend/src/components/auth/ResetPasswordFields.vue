<script setup lang="ts">
import AuthField from './AuthField.vue'
import { useAuthFlowContext } from '../../composables/authFlowContext'

const { resetPassword, resetConfirm, visible, togglePassword, switchResetStep } = useAuthFlowContext()
</script>

<template>
  <div class="reset-password-fields">
    <AuthField
      id="resetPassword"
      v-model="resetPassword"
      label="设置新密码"
      placeholder="设置新密码（至少 8 位，含字母和数字）"
      autocomplete="new-password"
      icon="lock"
      eye-key="resetPassword"
      :visible="visible.resetPassword"
      @toggle="togglePassword('resetPassword')"
    />
    <AuthField
      id="resetConfirm"
      v-model="resetConfirm"
      label="确认新密码"
      placeholder="再次输入新密码"
      autocomplete="new-password"
      icon="lock"
      eye-key="resetConfirm"
      :visible="visible.resetConfirm"
      @toggle="togglePassword('resetConfirm')"
    />
    <button type="button" class="back-code" @click="switchResetStep(0)">更换验证方式</button>
  </div>
</template>
