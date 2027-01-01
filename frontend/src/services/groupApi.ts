import type { ApiEnvelope } from '../types/auth'
import type { CreateGroupInput, DiscussionPage, GroupDemand, GroupDemandInput, GroupDetail, GroupInvitation, GroupSummary, ParticipatingGroupSummary } from '../types/group'
import type { GroupPreferenceDetail, GroupPreferenceInput, GroupPreferenceSummary } from '../types/preference'

async function request<T>(path: string, init?: RequestInit, emptyNotFoundMessage?: string): Promise<T> {
  const token = localStorage.getItem('tripmate_token') || sessionStorage.getItem('tripmate_token')
  const response = await fetch(path, {
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}), ...init?.headers },
    ...init,
  })
  const payload = await response.json().catch(() => null) as ApiEnvelope<T> | null
  if (response.status === 404 && emptyNotFoundMessage && payload?.message === emptyNotFoundMessage) return null as T
  if (!response.ok || !payload || payload.code !== 0) {
    throw new Error(payload?.message || '群组服务暂时不可用')
  }
  return payload.data as T
}

export const groupApi = {
  participating() {
    return request<ParticipatingGroupSummary[]>('/api/v1/groups/participating')
  },
  list() {
    return request<GroupSummary[]>('/api/v1/groups')
  },
  create(input: CreateGroupInput) {
    return request<GroupSummary>('/api/v1/groups', { method: 'POST', body: JSON.stringify(input) })
  },
  detail(groupId: number) {
    return request<GroupDetail>(`/api/v1/groups/${groupId}`)
  },
  discussion(groupId: number, page: number, size: number) {
    return request<DiscussionPage>(`/api/v1/groups/${groupId}/discussion?page=${page}&size=${size}`)
  },
  sendDiscussion(groupId: number, input: { clientMessageId: string; content: string }) {
    return request<DiscussionPage['items'][number]>(`/api/v1/groups/${groupId}/discussion`, {
      method: 'POST', body: JSON.stringify(input),
    })
  },
  participatingDemand(groupId: number) {
    return request<GroupDemand | null>(`/api/v1/groups/${groupId}/demand`, undefined, '群组需求不存在')
  },
  update(groupId: number, input: { targetCity?: string | null; travelDate?: string | null }) {
    return request<GroupSummary>(`/api/v1/groups/${groupId}`, { method: 'PATCH', body: JSON.stringify(input) })
  },
  demand(groupId: number) {
    return request<GroupDemand>(`/api/v1/groups/${groupId}/demand`)
  },
  updateDemand(groupId: number, input: GroupDemandInput) {
    return request<GroupDemand>(`/api/v1/groups/${groupId}/demand`, { method: 'PUT', body: JSON.stringify(input) })
  },
  preference(groupId: number) {
    return request<GroupPreferenceDetail>(`/api/v1/groups/${groupId}/preferences/me`)
  },
  updatePreference(groupId: number, input: GroupPreferenceInput) {
    return request<GroupPreferenceDetail>(`/api/v1/groups/${groupId}/preferences/me`, {
      method: 'PUT', body: JSON.stringify(input),
    })
  },
  preferenceSummary(groupId: number) {
    return request<GroupPreferenceSummary>(`/api/v1/groups/${groupId}/preferences/summary`)
  },
  inviteMember(groupId: number, userId: number) {
    return request<GroupInvitation>(`/api/v1/groups/${groupId}/invitations`, { method: 'POST', body: JSON.stringify({ userId }) })
  },
}
