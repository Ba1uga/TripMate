<script setup lang="ts">
import { useAuthFlowContext } from '../../composables/authFlowContext'
import AuthField from './AuthField.vue'
import AuthMethodTabs from './AuthMethodTabs.vue'
import CodeEntryFields from './CodeEntryFields.vue'
import PasswordLoginFields from './PasswordLoginFields.vue'
import ResetPasswordFields from './ResetPasswordFields.vue'
import SignupFields from './SignupFields.vue'

const flow = useAuthFlowContext()
const mode = flow.mode
const resetStep = flow.resetStep
const account = flow.account
const busy = flow.busy
const isAuth = flow.isAuth
const needsCode = flow.needsCode
const heading = flow.heading
const intro = flow.intro
const submitText = flow.submitText
const footerText = flow.footerText
const footerLink = flow.footerLink
const footerMode = flow.footerMode
const statusTone = flow.statusTone
const status = flow.status
</script>

<template>
  <form class="form" id="authForm" novalidate @submit.prevent="flow.submit">
    <h1 id="heading">{{ heading }}</h1>
    <p class="intro" id="intro">{{ intro }}</p>
    <AuthMethodTabs v-if="isAuth" />

    <AuthField
      id="account"
      v-model="account"
      label="手机号或邮箱"
      placeholder="手机号或邮箱"
      autocomplete="username"
      required
      @input="flow.onAccountInput"
    />
    <PasswordLoginFields v-if="mode === 'password'" />
    <CodeEntryFields v-if="needsCode" />
    <SignupFields v-if="mode === 'signup'" />
    <ResetPasswordFields v-if="mode === 'reset' && resetStep === 1" />

    <button class="submit" id="submit" type="submit" :disabled="busy">
      {{ busy ? '连接中…' : submitText }}
    </button>

    <template v-if="isAuth">
      <div class="divider">或使用其他方式</div>
      <div class="social">
        <button type="button" class="fb" aria-label="Facebook" @click="flow.social('Facebook')">f</button>
        <button type="button" class="google" aria-label="Google" @click="flow.social('Google')">G</button>
      </div>
    </template>

    <p class="footer">
      {{ footerText }}
      <a href="#switch" :data-switch="footerMode" @click.prevent="flow.switchMode(footerMode)">{{ footerLink }}</a>
    </p>
    <p class="status" id="status" :class="`status--${statusTone}`" role="status">{{ status }}</p>
  </form>
</template>
