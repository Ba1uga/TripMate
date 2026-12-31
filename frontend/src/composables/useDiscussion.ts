import { ref } from 'vue'
import { groupApi } from '../services/groupApi'
import type { DiscussionPage, GroupDetail } from '../types/group'

export interface DiscussionMessage { id:number; groupId:number; senderId:number; content:string; clientMessageId:string; createdAt:string }
export interface FailedDiscussionMessage {
  clientMessageId: string
  content: string
  error: string
  failedAt: string
}

export function isRetryableError(message: string) {
  return /网络|超时|timeout|temporar|503|502|504|ECONN|连接/i.test(message)
}

export interface DiscussionClient {
  load(groupId: number, page: number, size: number): Promise<DiscussionPage>
  send(groupId: number, input: { clientMessageId: string; content: string }): Promise<DiscussionMessage>
  detail(groupId: number): Promise<GroupDetail>
}

const defaultClient: DiscussionClient = {
  load: groupApi.discussion,
  send: groupApi.sendDiscussion,
  detail: groupApi.detail,
}

function storageKey(userId: number, groupId: number) {
  return `tripmate:failed-discussion:${userId}:${groupId}`
}

function readFailed(userId: number | null, groupId: number | null): FailedDiscussionMessage[] {
  if (userId === null || groupId === null || typeof sessionStorage === 'undefined') return []
  try {
    const saved: unknown = JSON.parse(sessionStorage.getItem(storageKey(userId, groupId)) || '[]')
    if (!Array.isArray(saved)) return []
    return saved.filter((item): item is FailedDiscussionMessage => Boolean(item)
      && typeof item.clientMessageId === 'string' && typeof item.content === 'string'
      && typeof item.error === 'string' && typeof item.failedAt === 'string')
  } catch {
    return []
  }
}

function writeFailed(userId: number | null, groupId: number | null, items: FailedDiscussionMessage[]) {
  if (userId === null || groupId === null || typeof sessionStorage === 'undefined') return
  const key = storageKey(userId, groupId)
  try {
    if (items.length) sessionStorage.setItem(key, JSON.stringify(items))
    else sessionStorage.removeItem(key)
  } catch {
    // Sending still reports its result when browser storage is unavailable.
  }
}

export function useDiscussion(client: DiscussionClient = defaultClient, initialUserId: number | null = null) {
  const messages = ref<DiscussionMessage[]>([]), loading = ref(false), sending = ref(false), error = ref(''), draft = ref('')
  const failedMessages = ref<FailedDiscussionMessage[]>([])
  let activeGroupId: number | null = null
  let activeUserId = initialUserId
  let contextRevision = 0
  const editingFailedId = ref<string | null>(null)

  function setContext(groupId: number, userId: number | null) {
    contextRevision++
    activeGroupId = groupId
    activeUserId = userId
    messages.value = []
    failedMessages.value = readFailed(userId, groupId)
    error.value = ''
  }

  async function load(groupId: number) {
    const revision = contextRevision
    loading.value = true
    error.value = ''
    try {
      const page = await client.load(groupId, 0, 50)
      if (revision === contextRevision && activeGroupId === groupId) messages.value = page.items
    } catch (cause) {
      if (revision === contextRevision && activeGroupId === groupId) error.value = cause instanceof Error ? cause.message : '加载失败'
    } finally {
      if (revision === contextRevision) loading.value = false
    }
  }

  function removeFailed(clientMessageId: string) {
    failedMessages.value = failedMessages.value.filter((item) => item.clientMessageId !== clientMessageId)
    writeFailed(activeUserId, activeGroupId, failedMessages.value)
  }

  function editFailed(item: FailedDiscussionMessage) {
    draft.value = item.content
    editingFailedId.value = item.clientMessageId
  }

  async function send(groupId: number, retryItem?: FailedDiscussionMessage) {
    const content = (retryItem?.content ?? draft.value).trim()
    if (!content || sending.value) return false
    const userId = activeUserId
    const revision = contextRevision
    const clientMessageId = retryItem?.clientMessageId ?? crypto.randomUUID()
    sending.value = true
    error.value = ''
    try {
      const saved = await client.send(groupId, { clientMessageId, content })
      const remaining = readFailed(userId, groupId).filter((item) => item.clientMessageId !== clientMessageId)
      writeFailed(userId, groupId, remaining)
      if (revision === contextRevision && activeGroupId === groupId) {
        messages.value = [saved, ...messages.value.filter((item) => item.id !== saved.id)]
        const editedId = editingFailedId.value
        if (!retryItem && editedId) {
          failedMessages.value = remaining.filter((item) => item.clientMessageId !== editedId)
          writeFailed(userId, groupId, failedMessages.value)
        } else {
          failedMessages.value = remaining
        }
        editingFailedId.value = null
        if (!retryItem) draft.value = ''
        await load(groupId)
      }
      return true
    } catch (cause) {
      const failure = { clientMessageId, content, error: cause instanceof Error ? cause.message : '发送失败', failedAt: new Date().toISOString() }
      const existing = readFailed(userId, groupId)
      const updated = existing.some((item) => item.clientMessageId === clientMessageId)
        ? existing.map((item) => item.clientMessageId === clientMessageId ? failure : item)
        : [...existing, failure]
      writeFailed(userId, groupId, updated)
      if (revision === contextRevision && activeGroupId === groupId) {
        failedMessages.value = updated
        error.value = failure.error
        editingFailedId.value = null
      }
      return false
    } finally {
      if (revision === contextRevision) sending.value = false
    }
  }

  async function retry(groupId: number, item: FailedDiscussionMessage) {
    if (!isRetryableError(item.error)) return false
    return send(groupId, item)
  }

  async function canRetry(groupId: number, userId: number): Promise<boolean> {
    try {
      const detail = await client.detail(groupId)
      return detail.id === groupId && detail.status === 'ACTIVE' && detail.members.some((member) => member.userId === userId)
    } catch {
      return false
    }
  }

  return { messages, loading, sending, error, draft, failedMessages, setContext, load, send, retry, canRetry, editFailed, removeFailed, isRetryableError }
}
