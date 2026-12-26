<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import TravelIllustration from './components/TravelIllustration.vue'

type Mode = 'login' | 'register'
type User = { id?: number; username?: string; nickname?: string; avatarUrl?: string }
type Authenticated = { token: string; tokenType?: string; user: User }
type ApiEnvelope<T> = { code: number; message: string; data: T | null }

const TOKEN_KEY = 'tripmate_token'
const REQUEST_TIMEOUT_MS = 12_000

const mode = ref<Mode>('login')
const loading = ref(false)
const notice = ref('')
const noticeTone = ref<'error' | 'success'>('error')
const showPassword = ref(false)
const loggedIn = ref(false)
const currentUser = ref<User | null>(null)
const form = reactive({ username: '', password: '', nickname: '' })
const errors = reactive({ username: '', password: '', nickname: '' })

const title = computed(() => mode.value === 'login' ? '登录 TripMate' : '创建你的旅程')
const submitLabel = computed(() => mode.value === 'login' ? '登录，继续出发' : '注册并开始规划')

function resetErrors() {
  errors.username = ''
  errors.password = ''
  errors.nickname = ''
}

function switchMode(next: Mode) {
  if (loading.value || mode.value === next) return
  mode.value = next
  resetErrors()
  notice.value = ''
  showPassword.value = false
}

function validate() {
  resetErrors()
  const username = form.username.trim()
  if (!username) errors.username = '请输入用户名'
  else if (username.length > 50) errors.username = '用户名最多 50 个字符'

  if (!form.password) errors.password = '请输入密码'
  else if (form.password.length > 128) errors.password = '密码最多 128 个字符'
  else if (mode.value === 'register' && form.password.length < 8) errors.password = '密码至少需要 8 个字符'

  if (mode.value === 'register') {
    const nickname = form.nickname.trim()
    if (!nickname) errors.nickname = '给自己取个昵称吧'
    else if (nickname.length > 50) errors.nickname = '昵称最多 50 个字符'
  }
  return !errors.username && !errors.password && !errors.nickname
}

function authHeaders(token = localStorage.getItem(TOKEN_KEY) ?? ''): HeadersInit {
  return token ? { Authorization: `Bearer ${token}` } : {}
}

async function request<T>(url: string, init: RequestInit = {}): Promise<T | null> {
  const controller = new AbortController()
  const timeout = window.setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS)
  try {
    const response = await fetch(url, { ...init, signal: controller.signal })
    const payload = await response.json().catch(() => null) as ApiEnvelope<T> | null
    if (!response.ok || !payload || payload.code !== 0) {
      throw new Error(payload?.message || '请求失败，请稍后再试')
    }
    return payload.data
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') {
      throw new Error('请求超时，请检查网络后重试')
    }
    throw error instanceof Error ? error : new Error('网络似乎有点拥挤，请稍后再试')
  } finally {
    window.clearTimeout(timeout)
  }
}

function clearLocalSession() {
  localStorage.removeItem(TOKEN_KEY)
  loggedIn.value = false
  currentUser.value = null
}

async function restoreSession() {
  const token = localStorage.getItem(TOKEN_KEY)
  if (!token) return
  loading.value = true
  try {
    const user = await request<User>('/api/v1/me', { headers: authHeaders(token) })
    if (!user) throw new Error('当前登录状态无效')
    currentUser.value = user
    loggedIn.value = true
  } catch (error) {
    const message = error instanceof Error ? error.message : ''
    if (message.includes('UNAUTHORIZED') || message.includes('请先登录')) {
      clearLocalSession()
    } else {
      noticeTone.value = 'error'
      notice.value = message || '暂时无法验证登录状态，请检查网络后重试'
    }
  } finally {
    loading.value = false
  }
}

async function submit() {
  notice.value = ''
  if (!validate()) return
  loading.value = true
  try {
    const endpoint = mode.value === 'login' ? '/api/v1/auth/login' : '/api/v1/auth/register'
    const body = mode.value === 'login'
      ? { username: form.username.trim(), password: form.password }
      : { username: form.username.trim(), password: form.password, nickname: form.nickname.trim(), avatarUrl: '' }
    const authenticated = await request<Authenticated>(endpoint, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
    })
    if (!authenticated?.token || !authenticated.user) throw new Error('服务器未返回有效登录状态')
    localStorage.setItem(TOKEN_KEY, authenticated.token)
    currentUser.value = authenticated.user
    loggedIn.value = true
    noticeTone.value = 'success'
    notice.value = mode.value === 'login' ? '登录成功，准备好出发了吗？' : '账号创建成功，旅程从这里开始。'
  } catch (error) {
    noticeTone.value = 'error'
    notice.value = error instanceof Error ? error.message : '网络似乎有点拥挤，请稍后再试'
  } finally {
    loading.value = false
  }
}

async function logout() {
  const token = localStorage.getItem(TOKEN_KEY)
  loading.value = true
  try {
    if (token) {
      await request<null>('/api/v1/auth/logout', {
        method: 'POST',
        headers: authHeaders(token),
      })
    }
  } catch {
    // Local cleanup still runs when the server is unavailable.
  } finally {
    clearLocalSession()
    form.password = ''
    showPassword.value = false
    notice.value = ''
    loading.value = false
  }
}

onMounted(restoreSession)
</script>

<template>
  <main class="auth-page">
    <div class="backdrop" aria-hidden="true"></div>
    <section class="auth-shell">
      <section class="art-side" aria-label="朋友们一起规划旅行">
        <div class="art-title"><span aria-hidden="true">↗</span>TripMate</div>
        <TravelIllustration />
        <div class="art-caption">把计划放一起，把旅程定下来。<small>偏好被看见 · 方案一起选 · 旅程一起走</small></div>
      </section>

      <section class="form-side" aria-labelledby="auth-title">
        <div v-if="!loggedIn" class="form" :aria-busy="loading">
          <h1 id="auth-title">{{ title }}</h1>
          <p class="intro">和朋友一起，把下一段旅程定下来。</p>
          <nav class="tabs" role="tablist" aria-label="认证方式">
            <button type="button" role="tab" :aria-selected="mode === 'login'" :class="{ active: mode === 'login' }" @click="switchMode('login')">密码登录</button>
            <button type="button" role="tab" :aria-selected="mode === 'register'" :class="{ active: mode === 'register' }" @click="switchMode('register')">注册账号</button>
          </nav>

          <form @submit.prevent="submit" novalidate>
            <div v-if="mode === 'register'" class="field-group">
              <label class="sr-only" for="nickname">昵称</label>
              <div class="field" :class="{ invalid: errors.nickname }">
                <span aria-hidden="true">☺</span>
                <input id="nickname" v-model="form.nickname" autocomplete="nickname" placeholder="旅途中大家怎么称呼你" :aria-invalid="!!errors.nickname" aria-describedby="nickname-error" />
              </div>
              <small v-if="errors.nickname" id="nickname-error" class="field-error">{{ errors.nickname }}</small>
            </div>

            <div class="field-group">
              <label class="sr-only" for="username">用户名</label>
              <div class="field" :class="{ invalid: errors.username }">
                <span aria-hidden="true">✉</span>
                <input id="username" v-model="form.username" autocomplete="username" placeholder="输入你的用户名" :aria-invalid="!!errors.username" aria-describedby="username-error" />
              </div>
              <small v-if="errors.username" id="username-error" class="field-error">{{ errors.username }}</small>
            </div>

            <div class="field-group">
              <label class="sr-only" for="password">密码</label>
              <div class="field" :class="{ invalid: errors.password }">
                <span aria-hidden="true">⌑</span>
                <input id="password" v-model="form.password" :type="showPassword ? 'text' : 'password'" :autocomplete="mode === 'register' ? 'new-password' : 'current-password'" placeholder="输入你的密码" :aria-invalid="!!errors.password" aria-describedby="password-error" />
                <button type="button" class="eye" :aria-label="showPassword ? '隐藏密码' : '显示密码'" @click="showPassword = !showPassword">{{ showPassword ? '隐藏' : '查看' }}</button>
              </div>
              <small v-if="errors.password" id="password-error" class="field-error">{{ errors.password }}</small>
            </div>

            <p v-if="notice" class="notice" :class="noticeTone" role="alert">{{ notice }}</p>
            <button class="submit" type="submit" :disabled="loading">
              <span>{{ loading ? '连接中…' : submitLabel }}</span><span aria-hidden="true">→</span>
            </button>
          </form>
          <p class="terms">继续即表示你同意 TripMate 的服务条款与隐私政策</p>
        </div>

        <div v-else class="welcome-wrap" aria-live="polite">
          <div class="welcome-icon" aria-hidden="true">✦</div>
          <p class="eyebrow">WELCOME ABOARD</p>
          <h2>嗨，{{ currentUser?.nickname || currentUser?.username || '旅伴' }}。</h2>
          <p>你的协作旅程已经准备好了，叫上朋友一起出发吧。</p>
          <div class="welcome-card">
            <span aria-hidden="true">◎</span>
            <div><strong>下一步：创建一个旅行计划</strong><small>把日期、预算和每个人的偏好放在一起。</small></div>
          </div>
          <button class="submit" type="button" :disabled="loading" @click="logout">{{ loading ? '退出中…' : '退出账号' }}</button>
        </div>
      </section>
    </section>
  </main>
</template>
