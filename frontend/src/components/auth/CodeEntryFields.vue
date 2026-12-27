<script setup lang="ts">
import AuthField from './AuthField.vue'
import { useAuthFlowContext } from '../../composables/authFlowContext'

const { code, busy, cooldown, codeButtonText, sendCode } = useAuthFlowContext()
</script>

<template>
  <div>
    <div class="code-row" id="codeRow">
      <AuthField
        id="code"
        v-model="code"
        label="验证码"
        placeholder="输入 6 位验证码"
        autocomplete="one-time-code"
        inputmode="numeric"
        :maxlength="6"
      />
      <button class="send-code" type="button" data-send :disabled="busy || !!cooldown" @click="sendCode">
        {{ codeButtonText }}
      </button>
    </div>
    <p class="hint">验证码有效期 5 分钟，请勿转发给他人。</p>
  </div>
</template>
