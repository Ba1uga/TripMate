export interface ApiEnvelope<T> {
  code: number
  message: string
  data: T | null
}

export type NotificationId = number | string

export interface NotificationItem {
  notificationId: NotificationId
  type: string
  friendRequestId: NotificationId
  actorId: NotificationId
  username: string
  nickname: string
  avatarUrl: string | null
  requestStatus: string
  createdAt: string
  readAt: string | null
  handledAt: string | null
}

export interface NotificationCounts {
  unread: number
  unhandled: number
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const token = localStorage.getItem('tripmate_token') || sessionStorage.getItem('tripmate_token')
  const response = await fetch(path, {
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}), ...init?.headers },
    ...init,
  })
  const payload = await response.json().catch(() => null) as ApiEnvelope<T> | null
  if (!response.ok || !payload || payload.code !== 0) {
    throw new Error(payload?.message || '通知服务暂时不可用')
  }
  return payload.data as T
}

export const notificationsApi = {
  list(handled: 'PENDING' | 'ALL' = 'PENDING') {
    return request<NotificationItem[]>(`/api/v1/notifications?handled=${handled}`)
  },
  counts() {
    return request<NotificationCounts>('/api/v1/notifications/counts')
  },
  markRead(notificationId: NotificationId) {
    return request<null>(`/api/v1/notifications/${encodeURIComponent(String(notificationId))}/read`, { method: 'POST' })
  },
  accept(friendRequestId: NotificationId) {
    return request<unknown>(`/api/v1/friend-requests/${encodeURIComponent(String(friendRequestId))}/accept`, { method: 'POST' })
  },
  reject(friendRequestId: NotificationId) {
    return request<unknown>(`/api/v1/friend-requests/${encodeURIComponent(String(friendRequestId))}/reject`, { method: 'POST' })
  },
}
