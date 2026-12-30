export interface ApiEnvelope<T> {
  code: number
  message: string
  data: T | null
}

export interface FriendRelationship {
  id: number
  userId: number
  username: string
  nickname: string
  avatarUrl: string
  status: string
  requesterId: number
  addresseeId: number
  createdAt: string
  respondedAt: string | null
  online: boolean
  remark?: string
}

export interface FriendUserMatch {
  userId: number
  username: string
  nickname: string
  avatarUrl: string
  relationshipId: number | null
  status: string | null
  requesterId: number | null
  addresseeId: number | null
}

export interface ConversationDto {
  id: number
  otherUserId: number
  otherNickname: string
  updatedAt: string
  lastMessageId: number | null
  lastContent: string | null
  muted: boolean
  pinned: boolean
}

export interface MessageDto {
  id: number
  conversationId: number
  senderId: number
  content: string
  clientMessageId: string
  createdAt: string
}

export interface MessagePageDto {
  items: MessageDto[]
  page: number
  size: number
}

export interface ConversationPreference {
  muted: boolean
  pinned: boolean
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const token = localStorage.getItem('tripmate_token') || sessionStorage.getItem('tripmate_token')
  const response = await fetch(path, {
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}), ...init?.headers },
    ...init,
  })
  const payload = await response.json().catch(() => null) as ApiEnvelope<T> | null
  if (!response.ok || !payload || payload.code !== 0) {
    throw new Error(payload?.message || '好友服务暂时不可用')
  }
  return payload.data as T
}

export const friendsApi = {
  listFriends(status = 'ACCEPTED') {
    return request<FriendRelationship[]>(`/api/v1/friends?status=${encodeURIComponent(status)}`)
  },
  searchUsers(query: string) {
    return request<FriendUserMatch[]>(`/api/v1/users/search?q=${encodeURIComponent(query)}`)
  },
  listFriendRequests(direction?: 'INCOMING' | 'OUTGOING', status = 'PENDING') {
    const query = new URLSearchParams({ status }); if (direction) query.set('direction', direction)
    return request<FriendRelationship[]>(`/api/v1/friend-requests?${query}`)
  },
  sendFriendRequest(userId: number) {
    return request<FriendRelationship>('/api/v1/friend-requests', { method: 'POST', body: JSON.stringify({ userId }) })
  },
  acceptFriendRequest(id: number) { return request<FriendRelationship>(`/api/v1/friend-requests/${id}/accept`, { method: 'POST' }) },
  rejectFriendRequest(id: number) { return request<FriendRelationship>(`/api/v1/friend-requests/${id}/reject`, { method: 'POST' }) },
  cancelFriendRequest(id: number) { return request<null>(`/api/v1/friend-requests/${id}`, { method: 'DELETE' }) },
  removeFriend(id: number) { return request<null>(`/api/v1/friends/${id}`, { method: 'DELETE' }) },
  saveRemark(id: number, remark: string) { return request<FriendRelationship>(`/api/v1/friends/${id}/remark`, { method: 'PUT', body: JSON.stringify({ remark }) }) },

  listConversations() {
    return request<ConversationDto[]>('/api/v1/conversations')
  },
  getMessages(conversationId: number, page = 0, size = 50) {
    const query = new URLSearchParams({ page: String(page), size: String(size) })
    return request<MessagePageDto>(`/api/v1/conversations/${conversationId}?${query}`)
  },
  createConversation(userId: number) {
    return request<ConversationDto>('/api/v1/conversations', {
      method: 'POST', body: JSON.stringify({ userId }),
    })
  },
  sendMessage(conversationId: number, input: { clientMessageId: string; content: string }) {
    return request<MessageDto>(`/api/v1/conversations/${conversationId}/messages`, {
      method: 'POST', body: JSON.stringify(input),
    })
  },
  markRead(conversationId: number, messageId: number) {
    return request<null>(`/api/v1/conversations/${conversationId}/read`, {
      method: 'POST', body: JSON.stringify({ messageId }),
    })
  },
  savePreference(conversationId: number, preference: ConversationPreference) {
    return request<ConversationPreference>(`/api/v1/conversations/${conversationId}/preferences`, {
      method: 'PUT', body: JSON.stringify(preference),
    })
  },
}
