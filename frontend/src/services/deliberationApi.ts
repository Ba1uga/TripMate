import type { ApiEnvelope } from '../types/auth'
import type { DeliberationDetail, DeliberationVote, DeliberationVersion } from '../types/deliberation'
import type { IntentConfirmation, IntentSuggestion } from '../types/deliberationIntent'

async function request<T>(path: string, init?: RequestInit, idempotencyKey?: string): Promise<T> {
  const token = localStorage.getItem('tripmate_token') || sessionStorage.getItem('tripmate_token')
  const response = await fetch(path, {
    ...init,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : {}),
      ...(init?.headers || {}),
    },
  })
  const payload = await response.json().catch(() => null) as ApiEnvelope<T> | null
  if (!response.ok || !payload || payload.code !== 0) throw new Error(payload?.message || '协商服务暂时不可用')
  return payload.data as T
}

export const deliberationApi = {
  list(groupId: number) { return request<DeliberationDetail[]>(`/api/v1/groups/${groupId}/deliberations`) },
  get(groupId: number, id: number) { return request<DeliberationDetail>(`/api/v1/groups/${groupId}/deliberations/${id}`) },
  create(groupId: number, topic: string) { return request<DeliberationDetail>(`/api/v1/groups/${groupId}/deliberations`, { method: 'POST', body: JSON.stringify({ topic }) }) },
  state(groupId: number, id: number, status: DeliberationDetail['status']) { return request<DeliberationDetail>(`/api/v1/groups/${groupId}/deliberations/${id}/state`, { method: 'PATCH', body: JSON.stringify({ status }) }) },
  addVersion(groupId: number, id: number, topicId: number, content: string, idempotencyKey?: string) { return request<DeliberationVersion>(`/api/v1/groups/${groupId}/deliberations/${id}/topics/${topicId}/versions`, { method: 'POST', body: JSON.stringify({ content }) }, idempotencyKey) },
  confirmVersion(groupId: number, id: number, topicId: number, versionId: number, idempotencyKey?: string) { return request<{ id: number; status: string; updatedAt: string }>(`/api/v1/groups/${groupId}/deliberations/${id}/topics/${topicId}/versions/${versionId}/confirm`, { method: 'POST' }, idempotencyKey) },
  vote(groupId: number, id: number, topicId: number, versionId: number, choice: DeliberationVote['choice'], idempotencyKey?: string) { return request<DeliberationVote>(`/api/v1/groups/${groupId}/deliberations/${id}/topics/${topicId}/votes/${versionId}`, { method: 'POST', body: JSON.stringify({ choice }) }, idempotencyKey) },
  startIntent(groupId: number, recentMessages: string[]) { return request<IntentSuggestion>(`/api/v1/groups/${groupId}/deliberations/intent`, { method: 'POST', body: JSON.stringify({ recentMessages }) }) },
  confirmIntent(groupId: number, intentId: number, topic: string) { return request<IntentConfirmation>(`/api/v1/groups/${groupId}/deliberations/intent/confirm`, { method: 'POST', body: JSON.stringify({ intentId, topic }) }) },
}
