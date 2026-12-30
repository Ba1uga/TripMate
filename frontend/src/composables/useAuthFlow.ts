import { computed, onBeforeUnmount, ref } from 'vue'
import { authApi } from '../services/authApi'
import type { AuthMode, Authenticated, ResetStep } from '../types/auth'

const TOKEN_KEY = 'tripmate_token'
const REMEMBER_KEY = 'tripmate_remember'
const KEEP_SESSION_KEY = 'tripmate_keep_session'
const PASSWORD_RULE = /^(?=.*[A-Za-z])(?=.*\d).{8,64}$/

export function useAuthFlow() {
  const mode = ref<AuthMode>('password')
  const resetStep = ref<ResetStep>(0)
  const account = ref('')
  const password = ref('')
  const code = ref('')
  const nickname = ref('')
  const signupPassword = ref('')
  const signupConfirm = ref('')
  const resetPassword = ref('')
  const resetConfirm = ref('')
  const remember = ref(localStorage.getItem(REMEMBER_KEY) === 'true')
  const keepSession = ref(localStorage.getItem(KEEP_SESSION_KEY) === 'true')
  const agree = ref(false)
  const status = ref('')
  const statusTone = ref<'error' | 'success'>('error')
  const busy = ref(false)
  const sentCode = ref(false)
  const cooldown = ref(0)
  const visible = ref<Record<string, boolean>>({
    password: false,
    signupPassword: false,
    signupConfirm: false,
    resetPassword: false,
    resetConfirm: false,
  })
  const resetToken = ref('')
  let cooldownTimer: number | undefined

  const savedToken = localStorage.getItem(TOKEN_KEY) || sessionStorage.getItem(TOKEN_KEY)
  if (savedToken) {
    status.value = '已保留登录状态。'
    statusTone.value = 'success'
  }

  const isAuth = computed(() => mode.value === 'password' || mode.value === 'code')
  const needsCode = computed(() => mode.value === 'code' || mode.value === 'signup' || (mode.value === 'reset' && resetStep.value === 0))
  const heading = computed(() => ({
    password: '登录 TripMate',
    code: '验证码登录',
    signup: '创建 TripMate 账号',
    reset: resetStep.value === 0 ? '找回密码' : '设置新密码',
  })[mode.value])
  const intro = computed(() => ({
    password: '和朋友一起，把下一段旅程定下来。',
    code: '验证后即可回到你和朋友的共同计划。',
    signup: '注册后邀请伙伴，一起把旅行方案定下来。',
    reset: resetStep.value === 0 ? '先验证已绑定的手机号或邮箱，通过后再设置新密码。' : '请设置一个新的登录密码。',
  })[mode.value])
  const submitText = computed(() => ({
    password: '开始规划',
    code: '登录',
    signup: '创建账号',
    reset: resetStep.value === 0 ? '验证并继续' : '确认重置密码',
  })[mode.value])
  const footerText = computed(() => mode.value === 'reset' ? '' : mode.value === 'signup' ? '已有账号？' : '还没有账号？')
  const footerLink = computed(() => mode.value === 'password' || mode.value === 'code' ? '立即注册' : '返回登录')
  const footerMode = computed<AuthMode>(() => isAuth.value ? 'signup' : 'password')
  const codeButtonText = computed(() => cooldown.value ? `重新发送 ${cooldown.value}s` : '获取验证码')

  function setStatus(message: string, tone: 'error' | 'success' = 'error') {
    status.value = message
    statusTone.value = tone
  }

  function clearStatus() {
    status.value = ''
  }

  function contactKind() {
    const value = account.value.trim()
    if (/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value)) return 'email'
    if (/^\+?[0-9 ()-]{8,20}$/.test(value) && value.replace(/\D/g, '').length >= 8) return 'phone'
    return ''
  }

  function validContact() {
    if (contactKind()) return true
    setStatus(account.value.trim() ? '请输入有效的手机号或邮箱。' : '请先输入手机号或邮箱。')
    document.querySelector<HTMLInputElement>('#account')?.focus()
    return false
  }

  function switchMode(next: AuthMode) {
    mode.value = next
    if (next !== 'reset') resetStep.value = 0
    sentCode.value = false
    code.value = ''
    clearStatus()
  }

  function switchResetStep(step: ResetStep) {
    resetStep.value = step
    sentCode.value = false
    code.value = ''
    clearStatus()
  }

  function onAccountInput() {
    if (sentCode.value) {
      sentCode.value = false
      setStatus('联系方式已修改，请等待倒计时结束后重新获取验证码。')
    } else if (status.value) {
      clearStatus()
    }
  }

  function codePurpose() {
    if (mode.value === 'signup') return 'signup'
    return mode.value === 'reset' ? 'reset' : 'login'
  }

  function togglePassword(name: string) {
    visible.value[name] = !visible.value[name]
  }

  async function sendCode() {
    if (!validContact() || cooldown.value) return
    busy.value = true
    try {
      await authApi.sendCode(account.value.trim(), codePurpose())
      sentCode.value = true
      cooldown.value = 60
      setStatus(`验证码已发送到你的${contactKind() === 'email' ? '邮箱' : '手机'}，5 分钟内有效。`, 'success')
      cooldownTimer = window.setInterval(() => {
        cooldown.value -= 1
        if (cooldown.value <= 0 && cooldownTimer) {
          window.clearInterval(cooldownTimer)
          cooldownTimer = undefined
        }
      }, 1000)
    } catch (error) {
      setStatus(error instanceof Error ? error.message : '暂时无法发送验证码。')
    } finally {
      busy.value = false
    }
  }

  function validateForm() {
    clearStatus()
    if (!validContact()) return false
    if (mode.value === 'password' && !password.value) {
      setStatus('请输入密码。')
      return false
    }
    if ((mode.value === 'code' || mode.value === 'signup' || (mode.value === 'reset' && resetStep.value === 0)) && !sentCode.value) {
      setStatus('请先获取验证码，再输入收到的验证码。')
      document.querySelector<HTMLInputElement>('#code')?.focus()
      return false
    }
    if (needsCode.value && !/^\d{6}$/.test(code.value.trim())) {
      setStatus('请输入 6 位数字验证码。')
      document.querySelector<HTMLInputElement>('#code')?.focus()
      return false
    }
    if (mode.value === 'signup') {
      if (nickname.value.trim().length < 2 || nickname.value.trim().length > 24) {
        setStatus('昵称长度须为 2 至 24 个字符。')
        return false
      }
      if (!PASSWORD_RULE.test(signupPassword.value)) {
        setStatus('密码需为 8–64 位，并至少包含一个字母和一个数字。')
        return false
      }
      if (signupPassword.value !== signupConfirm.value) {
        setStatus('两次输入的密码不一致，请检查后重试。')
        return false
      }
      if (!agree.value) {
        setStatus('请先阅读并同意服务条款与隐私政策。')
        return false
      }
    }
    if (mode.value === 'reset' && resetStep.value === 1) {
      if (!PASSWORD_RULE.test(resetPassword.value)) {
        setStatus('密码需为 8–64 位，并至少包含一个字母和一个数字。')
        return false
      }
      if (resetPassword.value !== resetConfirm.value) {
        setStatus('两次输入的新密码不一致，请检查后重试。')
        return false
      }
    }
    return true
  }

  function saveSession(auth: Authenticated) {
    const storage = remember.value ? localStorage : sessionStorage
    const otherStorage = remember.value ? sessionStorage : localStorage
    otherStorage.removeItem(TOKEN_KEY)
    storage.setItem(TOKEN_KEY, auth.token)
    localStorage.setItem(REMEMBER_KEY, String(remember.value))
    localStorage.setItem(KEEP_SESSION_KEY, String(keepSession.value))
  }

  async function submit() {
    if (!validateForm()) return
    busy.value = true
    try {
      if (mode.value === 'password') {
        saveSession(await authApi.login(account.value.trim(), password.value, remember.value && keepSession.value))
        setStatus('登录成功，准备好出发了吗？', 'success')
        window.location.hash = '#/'
      } else if (mode.value === 'code') {
        saveSession(await authApi.loginByCode(account.value.trim(), code.value.trim(), remember.value && keepSession.value))
        setStatus('登录成功，准备好出发了吗？', 'success')
        window.location.hash = '#/'
      } else if (mode.value === 'signup') {
        saveSession(await authApi.register({
          username: account.value.trim(),
          nickname: nickname.value.trim(),
          password: signupPassword.value,
          code: code.value.trim(),
          agree: agree.value,
        }))
        setStatus('账号创建成功，旅程从这里开始。', 'success')
        window.location.hash = '#/'
      } else if (resetStep.value === 0) {
        const result = await authApi.verifyPasswordReset(account.value.trim(), code.value.trim())
        resetToken.value = result.resetToken
        switchResetStep(1)
        setStatus('验证通过，请设置新密码。', 'success')
      } else {
        await authApi.resetPassword(account.value.trim(), resetToken.value, resetPassword.value)
        switchMode('password')
        setStatus('密码已重置，请使用新密码登录。', 'success')
      }
    } catch (error) {
      setStatus(error instanceof Error ? error.message : '网络似乎有点拥挤，请稍后再试')
    } finally {
      busy.value = false
    }
  }

  function legal(name: string) {
    setStatus(`${name}页面尚未接入。`)
  }

  function social(name: string) {
    setStatus(`${name} 第三方登录尚未接入。`)
  }

  onBeforeUnmount(() => {
    if (cooldownTimer) window.clearInterval(cooldownTimer)
  })

  return {
    account, agree, busy, code, codeButtonText, cooldown, footerLink, footerMode, footerText,
    heading, intro, isAuth, keepSession, mode, needsCode, nickname, onAccountInput, password,
    remember, resetConfirm, resetPassword, resetStep, sendCode, setStatus, signupConfirm,
    signupPassword, social, status, statusTone, submit, submitText, switchMode, switchResetStep,
    togglePassword, visible, legal,
  }
}
