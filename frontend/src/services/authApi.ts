import type { ApiEnvelope, Authenticated, User } from '../types/auth'

const JSON_HEADERS = { 'Content-Type': 'application/json' }

async function request<T>(url: string, body: unknown): Promise<T> {
  const controller = new AbortController()
  const timeout = window.setTimeout(() => controller.abort(), 15000)
  let response: Response
  try {
    response = await fetch(url, {
      method: 'POST',
      headers: JSON_HEADERS,
      body: JSON.stringify(body),
      signal: controller.signal,
    })
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') {
      throw new Error('请求超时：后端验证码服务未在 15 秒内响应')
    }
    throw error
  } finally {
    window.clearTimeout(timeout)
  }
  const payload = await response.json().catch(() => null) as ApiEnvelope<T> | null

  if (!response.ok || !payload || payload.code !== 0) {
    throw new Error(payload?.message || '请求失败，请稍后再试')
  }

  return payload.data as T
}

export const authApi = {
  async me(token: string): Promise<User> {
    const response = await fetch('/api/v1/me', {
      headers: { Authorization: `Bearer ${token}` },
    })
    const payload = await response.json().catch(() => null) as ApiEnvelope<unknown> | null
    if (!response.ok || !payload || payload.code !== 0) {
      throw new Error(payload?.message || '登录状态已失效')
    }
    return payload.data as User
  },
  sendCode(username: string, purpose: string) {
    return request<null>('/api/v1/auth/code/send', { username, purpose })
  },

  login(username: string, password: string, keepSession: boolean) {
    return request<Authenticated>('/api/v1/auth/login', { username, password, keepSession })
  },

  loginByCode(username: string, code: string, keepSession: boolean) {
    return request<Authenticated>('/api/v1/auth/code/login', { username, code, keepSession })
  },

  register(input: { username: string; nickname: string; password: string; code: string; agree: boolean }) {
    return request<Authenticated>('/api/v1/auth/register', { ...input, avatarUrl: '' })
  },

  verifyPasswordReset(username: string, code: string) {
    return request<{ resetToken: string }>('/api/v1/auth/password/verify', { username, code })
  },

  resetPassword(username: string, resetToken: string, password: string) {
    return request<null>('/api/v1/auth/password/reset', { username, resetToken, password })
  },
}
