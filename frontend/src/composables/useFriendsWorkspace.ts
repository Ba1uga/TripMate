import { computed, onScopeDispose, ref, watch } from 'vue'
import { friendsApi } from '../services/friendsApi'
import type { ConversationDto, FriendRelationship, MessageDto } from '../services/friendsApi'

export interface WorkspaceMessage {
  id?: number
  from: 'them' | 'me'
  text: string
  time: string
  read?: boolean
}

export interface WorkspaceFriend {
  id: string
  userId?: number
  relationshipId?: number
  conversationId?: number
  name: string
  initial: string
  online: boolean
  time: string
  updatedAt?: string
  preview: string
  unread: number
  trip: string
  tripMeta: string
  tags: string[]
  messages: WorkspaceMessage[]
  pinned: boolean
  muted: boolean
}

// Real friend data is the default; enable mock data explicitly for visual demos.
const MOCK_MODE = import.meta.env.VITE_FRIENDS_MOCK === 'true'
const mockFriends: WorkspaceFriend[] = [
  { id: 'zhou', name: '周野', initial: '周', online: true, time: '09:42', preview: '下次一起去杭州？', unread: 2, trip: '杭州秋日小组', tripMeta: '10 月 18—20 日 · 4 位同行者', tags: ['周末出发', '喜欢慢游', '预算友好'], pinned: false, muted: false, messages: [{ from: 'them', text: '你看到杭州那个周末计划了吗？', time: '09:35' }, { from: 'me', text: '看到了！如果周六出发，我可以一起。', time: '09:38', read: true }, { from: 'them', text: '太好了，我把路线和预算再整理一下。我们晚点一起看？', time: '09:42' }] },
  { id: 'lin', name: '林小满', initial: '林', online: true, time: '昨天', preview: '我把苏州的路线发你了', unread: 1, trip: '苏州慢游 · 周末两日', tripMeta: '6 月 14—15 日 · 3 位同行者', tags: ['古城散步', '咖啡店', '慢节奏'], pinned: false, muted: false, messages: [{ from: 'them', text: '苏州那家民宿我问过啦，周末还有房。', time: '昨天 20:16' }, { from: 'me', text: '太好啦，我把路线也同步到计划里。', time: '昨天 20:22', read: true }] },
  { id: 'xu', name: '许一禾', initial: '许', online: false, time: '周二', preview: '预算我今晚补上', unread: 0, trip: '周末徒步小组', tripMeta: '计划中 · 3 位同行者', tags: ['轻徒步', '自然风景', '早起型'], pinned: false, muted: false, messages: [{ from: 'them', text: '我倾向山脚，早上出门方便。预算我今晚补上', time: '周二 18:14' }] },
  { id: 'chen', name: '陈念', initial: '陈', online: true, time: '周一', preview: '海边日落还算我一个', unread: 0, trip: '舟山看日落', tripMeta: '6 月 21 日 · 5 位同行者', tags: ['海边', '日落', '随性出发'], pinned: false, muted: false, messages: [{ from: 'them', text: '海边日落还算我一个，别把我落下。', time: '周一 16:31' }] },
]

function formatTime(value: string) {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false })
}

export function useFriendsWorkspace() {
  const friends = ref<WorkspaceFriend[]>(structuredClone(mockFriends))
  const query = ref('')
  const filter = ref<'all' | 'unread' | 'online'>('all')
  const selectedId = ref('zhou')
  const draft = ref('')
  const detailsOpen = ref(false)
  const drafts = ref<Record<string, string>>({})
  const loading = ref(false)
  const usingFallback = ref(MOCK_MODE)
  const error = ref('')
  let refreshTimer: ReturnType<typeof setInterval> | undefined
  const selected = computed(() => friends.value.find((friend) => friend.id === selectedId.value) ?? friends.value[0])
  const visibleFriends = computed(() => friends.value.filter((friend) => {
    const matches = `${friend.name} ${friend.preview}`.includes(query.value)
    return matches && (filter.value === 'all' || (filter.value === 'unread' && friend.unread > 0) || (filter.value === 'online' && friend.online))
  }))

  watch(selectedId, (next, previous) => {
    if (previous) drafts.value[previous] = draft.value
    draft.value = drafts.value[next] ?? ''
  })

  function fromApi(relationship: FriendRelationship, conversation?: ConversationDto): WorkspaceFriend {
    const name = relationship.remark || relationship.nickname || relationship.username || `好友 ${relationship.userId}`
    return { id: String(relationship.userId), userId: relationship.userId, relationshipId: relationship.id, conversationId: conversation?.id, name, initial: [...name][0] ?? '?', online: relationship.online, time: conversation ? formatTime(conversation.updatedAt) : '', updatedAt: conversation?.updatedAt, preview: conversation?.lastContent ?? '开始一段新的对话', unread: 0, trip: '好友对话', tripMeta: '行程信息由好友资料服务提供', tags: [], messages: [], pinned: conversation?.pinned ?? false, muted: conversation?.muted ?? false }
  }

  function fromMessage(message: MessageDto, peerUserId?: number): WorkspaceMessage {
    return { id: message.id, from: message.senderId === peerUserId ? 'them' : 'me', text: message.content, time: formatTime(message.createdAt) }
  }

  async function load() {
    if (MOCK_MODE) return
    loading.value = true
    error.value = ''
    try {
      const [relationships, conversations] = await Promise.all([friendsApi.listFriends(), friendsApi.listConversations()])
      const conversationByUser = new Map(conversations.map((conversation) => [conversation.otherUserId, conversation]))
      friends.value = relationships.map((relationship) => fromApi(relationship, conversationByUser.get(relationship.userId)))
      if (!friends.value.some((friend) => friend.id === selectedId.value)) selectedId.value = friends.value[0]?.id ?? ''
      usingFallback.value = false
    } catch (cause) {
      error.value = cause instanceof Error ? cause.message : '好友加载失败'
      usingFallback.value = true
      friends.value = structuredClone(mockFriends)
    } finally {
      loading.value = false
    }
  }

  function startPresenceRefresh() {
    if (MOCK_MODE || refreshTimer) return
    refreshTimer = setInterval(() => { void refreshPresence() }, 30_000)
  }

  async function refreshPresence() {
    if (MOCK_MODE || usingFallback.value) return
    try {
      const relationships = await friendsApi.listFriends()
      const onlineByUser = new Map(relationships.map((relationship) => [String(relationship.userId), relationship.online]))
      friends.value = friends.value.map((friend) => onlineByUser.has(friend.id)
        ? { ...friend, online: onlineByUser.get(friend.id) ?? false }
        : friend)
    } catch {
      // Keep the last known state when a transient refresh fails.
    }
  }

  function stopPresenceRefresh() {
    if (refreshTimer) clearInterval(refreshTimer)
    refreshTimer = undefined
  }

  onScopeDispose(stopPresenceRefresh)

  async function selectFriend(friend: WorkspaceFriend) {
    selectedId.value = friend.id
    friend.unread = 0
    if (usingFallback.value || !friend.conversationId) return
    try {
      const page = await friendsApi.getMessages(friend.conversationId)
      friend.messages = [...page.items].reverse().map((message) => fromMessage(message, friend.userId))
      const latestId = page.items[0]?.id
      if (latestId) await friendsApi.markRead(friend.conversationId, latestId)
    } catch (cause) {
      error.value = cause instanceof Error ? cause.message : '消息加载失败'
    }
  }

  async function sendMessage() {
    const text = draft.value.trim()
    if (!text || !selected.value) return
    const now = new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false })
    if (usingFallback.value) {
      selected.value.messages.push({ from: 'me', text, time: now })
    } else {
      try {
        let conversationId = selected.value.conversationId
        if (!conversationId && selected.value.userId) {
          const conversation = await friendsApi.createConversation(selected.value.userId)
          conversationId = conversation.id
          selected.value.conversationId = conversationId
        }
        if (!conversationId) throw new Error('当前好友尚未建立对话')
        const message = await friendsApi.sendMessage(conversationId, { clientMessageId: crypto.randomUUID(), content: text })
        selected.value.messages.push(fromMessage(message, selected.value.userId))
      } catch (cause) {
        error.value = cause instanceof Error ? cause.message : '消息发送失败'
        return
      }
    }
    selected.value.preview = text
    selected.value.time = '刚刚'
    draft.value = ''
  }

  async function togglePinned() {
    if (!selected.value) return
    const next = !selected.value.pinned
    if (!usingFallback.value) {
      try {
        if (!selected.value.conversationId) throw new Error('当前好友尚未建立对话，无法保存偏好')
        await friendsApi.savePreference(selected.value.conversationId, { pinned: next, muted: selected.value.muted })
      }
      catch (cause) { error.value = cause instanceof Error ? cause.message : '偏好保存失败'; return }
    }
    selected.value.pinned = next
  }

  async function toggleMuted() {
    if (!selected.value) return
    const next = !selected.value.muted
    if (!usingFallback.value) {
      try {
        if (!selected.value.conversationId) throw new Error('当前好友尚未建立对话，无法保存偏好')
        await friendsApi.savePreference(selected.value.conversationId, { pinned: selected.value.pinned, muted: next })
      }
      catch (cause) { error.value = cause instanceof Error ? cause.message : '偏好保存失败'; return }
    }
    selected.value.muted = next
  }

  async function saveRemark(value: string) {
    if (!selected.value) return
    const text = value.trim()
    if (text.length > 50 || /[\r\n<>]/.test(text)) { error.value = '备注最多50个字符且不能换行或包含HTML'; return }
    if (usingFallback.value) return
    const updated = await friendsApi.saveRemark(selected.value.relationshipId ?? Number(selected.value.id), text)
    const index = friends.value.findIndex((friend) => friend.id === selected.value?.id)
    if (index >= 0) {
      const friend = friends.value[index]
      const name = updated.remark || updated.nickname || updated.username || `好友 ${updated.userId}`
      friend.name = name
      friend.initial = [...name][0] ?? '?'
    }
  }

  return { friends, query, filter, selectedId, draft, detailsOpen, loading, usingFallback, error, selected, visibleFriends, load, startPresenceRefresh, stopPresenceRefresh, selectFriend, sendMessage, togglePinned, toggleMuted, saveRemark }
}
