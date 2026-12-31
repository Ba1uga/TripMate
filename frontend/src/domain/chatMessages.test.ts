import { describe, expect, it } from 'vitest'
import { formatMessageTime, messageSenderName, orderMessages, type ChatMessage } from './chatMessages'

const message = (id: number, createdAt: string, senderId: number | null = 1): ChatMessage => ({ id, senderId, content: `msg${id}`, createdAt })

describe('orderMessages', () => {
  it('按时间升序排列', () => {
    const result = orderMessages([message(1, '2026-06-15T10:00:00Z'), message(2, '2026-06-15T09:00:00Z'), message(3, '2026-06-15T11:00:00Z')])
    expect(result.map((m) => m.id)).toEqual([2, 1, 3])
  })

  it('时间无法解析时按 id 升序兜底', () => {
    const result = orderMessages([message(3, 'invalid'), message(1, 'invalid'), message(2, 'invalid')])
    expect(result.map((m) => m.id)).toEqual([1, 2, 3])
  })

  it('不改变原数组', () => {
    const input = [message(2, '2026-06-15T10:00:00Z'), message(1, '2026-06-15T09:00:00Z')]
    orderMessages(input)
    expect(input.map((m) => m.id)).toEqual([2, 1])
  })
})

describe('messageSenderName', () => {
  const members = new Map([
    [7, { nickname: '周野', username: 'zhou' }],
    [8, { nickname: null, username: 'lin' }],
  ])

  it('昵称优先于用户名', () => {
    expect(messageSenderName(7, members)).toBe('周野')
  })

  it('无昵称时回退用户名', () => {
    expect(messageSenderName(8, members)).toBe('lin')
  })

  it('发送者不在成员列表时回落为成员', () => {
    expect(messageSenderName(99, members)).toBe('成员')
  })

  it('系统消息显示为系统', () => {
    expect(messageSenderName(null, members)).toBe('系统')
  })
})

describe('formatMessageTime', () => {
  const now = new Date(2026, 5, 15, 12, 0) // 2026-06-15 12:00 本地时间

  it('当天只显示时分', () => {
    expect(formatMessageTime('2026-06-15T08:30:00', now)).toBe('08:30')
  })

  it('昨天显示 昨天 前缀', () => {
    expect(formatMessageTime('2026-06-14T20:16:00', now)).toBe('昨天 20:16')
  })

  it('同年更早显示月日', () => {
    expect(formatMessageTime('2026-06-01T09:05:00', now)).toBe('6月1日 09:05')
  })

  it('跨年显示完整年月日', () => {
    expect(formatMessageTime('2025-12-31T23:59:00', now)).toBe('2025年12月31日 23:59')
  })

  it('无法解析返回空串', () => {
    expect(formatMessageTime('not-a-date', now)).toBe('')
  })
})
