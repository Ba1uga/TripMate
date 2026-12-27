<script setup lang="ts">
import AuthField from './AuthField.vue'
import { useAuthFlowContext } from '../../composables/authFlowContext'

const { nickname, signupPassword, signupConfirm, visible, togglePassword, agree, legal } = useAuthFlowContext()
</script>

<template>
  <div class="signup-fields">
    <AuthField
      id="nickname"
      v-model="nickname"
      label="昵称"
      placeholder="你的昵称（同行伙伴会看到）"
      autocomplete="nickname"
      icon="user"
      :minlength="2"
      :maxlength="24"
    />
    <AuthField
      id="signupPassword"
      v-model="signupPassword"
      label="设置密码"
      placeholder="设置密码（至少 8 位，含字母和数字）"
      autocomplete="new-password"
      icon="lock"
      eye-key="signupPassword"
      :visible="visible.signupPassword"
      @toggle="togglePassword('signupPassword')"
    />
    <AuthField
      id="signupConfirm"
      v-model="signupConfirm"
      label="确认密码"
      placeholder="再次输入密码"
      autocomplete="new-password"
      icon="lock"
      eye-key="signupConfirm"
      :visible="visible.signupConfirm"
      @toggle="togglePassword('signupConfirm')"
    />
    <label class="checkline">
      <input v-model="agree" id="agree" type="checkbox" />
      <span>我已阅读并同意&#32;<a href="#terms" data-legal="服务条款" @click.prevent="legal('服务条款')">《服务条款》</a>和<a href="#privacy" data-legal="隐私政策" @click.prevent="legal('隐私政策')">《隐私政策》</a></span>
    </label>
  </div>
</template>
