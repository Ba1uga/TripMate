import type { ApiEnvelope } from '../types/auth'

export interface DayPlanApiDetail {
  id: number
  groupId: number
  status: 'DRAFT' | 'CONFIRMED'
  overview: unknown
  conflicts: unknown
  votesFor: number
  votesAgainst: number
  createdAt: string
  confirmedAt: string | null
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const token = localStorage.getItem('tripmate_token') || sessionStorage.getItem('tripmate_token')
  const response = await fetch(path, {
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    ...init,
  })
  const payload = await response.json().catch(() => null) as ApiEnvelope<T> | null
  if (!response.ok || !payload || payload.code !== 0) throw new Error(payload?.message || '当天计划服务暂时不可用')
  return payload.data as T
}

export const dayPlanApi = {
  latest(groupId: number) {
    return request<DayPlanApiDetail | null>(`/api/v1/groups/${groupId}/day-plans/latest`)
  },
  generate(groupId: number) {
    return request<DayPlanApiDetail>(`/api/v1/groups/${groupId}/day-plans`, { method: 'POST' })
  },
  get(groupId: number, planId: number) {
    return request<DayPlanApiDetail>(`/api/v1/groups/${groupId}/day-plans/${planId}`)
  },
  vote(groupId: number, planId: number, choice: 'FOR' | 'AGAINST') {
    return request<DayPlanApiDetail>(`/api/v1/groups/${groupId}/day-plans/${planId}/votes`, { method: 'POST', body: JSON.stringify({ choice }) })
  },
}
