import type { ApiEnvelope } from '../types/auth'
import type { CreateGroupInput, GroupDemand, GroupDemandInput, GroupDetail, GroupInvitation, GroupSummary } from '../types/group'

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const token = localStorage.getItem('tripmate_token') || sessionStorage.getItem('tripmate_token')
  const response = await fetch(path, {
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}), ...init?.headers },
    ...init,
  })
  const payload = await response.json().catch(() => null) as ApiEnvelope<T> | null
  if (!response.ok || !payload || payload.code !== 0) {
    throw new Error(payload?.message || '群组服务暂时不可用')
  }
  return payload.data as T
}

export const groupApi = {
  list() {
    return request<GroupSummary[]>('/api/v1/groups')
  },
  create(input: CreateGroupInput) {
    return request<GroupSummary>('/api/v1/groups', { method: 'POST', body: JSON.stringify(input) })
  },
  detail(groupId: number) {
    return request<GroupDetail>(`/api/v1/groups/${groupId}`)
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
  inviteMember(groupId: number, userId: number) {
    return request<GroupInvitation>(`/api/v1/groups/${groupId}/invitations`, { method: 'POST', body: JSON.stringify({ userId }) })
  },
}
