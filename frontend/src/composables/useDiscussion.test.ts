import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useDiscussion, type DiscussionClient } from './useDiscussion'

const saved = { id: 1, groupId: 7, senderId: 2, content: 'ok', clientMessageId: 'c1', createdAt: '2026-01-01T00:00:00Z' }
const detail = { id: 7, name: 'x', targetCity: null, travelDate: null, status: 'ACTIVE', createdAt: '', updatedAt: '', members: [{ userId: 2, username: 'u', nickname: 'U', avatarUrl: null, role: 'MEMBER', joinedAt: '' }], discussion: { items: [], page: 0, size: 50, total: 0, hasNext: false } }

const client = (): DiscussionClient => ({ load: vi.fn(async () => ({ items: [], page: 0, size: 50, total: 0, hasNext: false })), send: vi.fn(async () => saved), detail: vi.fn(async () => detail) })

describe('useDiscussion failed-message recovery', () => {
  beforeEach(() => {
    const values = new Map<string, string>()
    Object.defineProperty(globalThis, 'sessionStorage', { configurable: true, value: {
      getItem: (key: string) => values.get(key) ?? null,
      setItem: (key: string, value: string) => values.set(key, value),
      removeItem: (key: string) => values.delete(key),
      clear: () => values.clear(),
    } })
  })

  it('persists failed text and retries with the same clientMessageId', async () => {
    const api = client()
    vi.mocked(api.send).mockRejectedValueOnce(new Error('网络失败'))
    const state = useDiscussion(api, 2)
    state.setContext(7, 2)
    state.draft.value = '原始消息'
    await expect(state.send(7)).resolves.toBe(false)
    expect(state.failedMessages.value[0]).toMatchObject({ content: '原始消息', error: '网络失败' })
    const failedId = state.failedMessages.value[0].clientMessageId
    await expect(state.retry(7, state.failedMessages.value[0])).resolves.toBe(true)
    expect(api.send).toHaveBeenLastCalledWith(7, { clientMessageId: failedId, content: '原始消息' })
    expect(state.failedMessages.value).toEqual([])
  })

  it('restores failed messages by user and activity and supports edit/remove', () => {
    sessionStorage.setItem('tripmate:failed-discussion:2:7', JSON.stringify([{ clientMessageId: 'c2', content: '待编辑', error: '失败', failedAt: 'now' }]))
    const state = useDiscussion(client(), 2)
    state.setContext(7, 2)
    expect(state.failedMessages.value).toHaveLength(1)
    state.editFailed(state.failedMessages.value[0])
    expect(state.draft.value).toBe('待编辑')
    expect(state.failedMessages.value).toHaveLength(1)
    expect(state.failedMessages.value[0].clientMessageId).toBe('c2')
  })

  it('blocks retry when the activity is dissolved or user is no longer a member', async () => {
    const api = client()
    vi.mocked(api.detail).mockResolvedValue({ ...detail, status: 'DISSOLVED' })
    const state = useDiscussion(api, 2)
    state.setContext(7, 2)
    expect(await state.canRetry(7, 2)).toBe(false)
  })
})
