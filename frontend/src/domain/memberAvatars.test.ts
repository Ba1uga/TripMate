import { describe, expect, it } from 'vitest'
import { memberAvatars } from './memberAvatars'
import type { GroupMember } from '../types/group'

const member = (userId: number): GroupMember => ({
  userId,
  username: `user${userId}`,
  nickname: `昵称${userId}`,
  avatarUrl: null,
  role: 'MEMBER',
  joinedAt: '2026-06-01T00:00:00Z',
})

describe('memberAvatars', () => {
  it('成员数不超过上限时展示全部且无溢出', () => {
    const result = memberAvatars([member(1), member(2), member(3)])
    expect(result.shown).toHaveLength(3)
    expect(result.overflow).toBe(0)
  })

  it('成员数刚好等于上限时不溢出', () => {
    const result = memberAvatars([member(1), member(2), member(3), member(4), member(5)])
    expect(result.shown).toHaveLength(5)
    expect(result.overflow).toBe(0)
  })

  it('成员数超过上限时只展示上限数量并把剩余折叠为 +N', () => {
    const members = [member(1), member(2), member(3), member(4), member(5), member(6), member(7), member(8)]
    const result = memberAvatars(members)
    expect(result.shown).toHaveLength(5)
    expect(result.shown.map((m) => m.userId)).toEqual([1, 2, 3, 4, 5])
    expect(result.overflow).toBe(3)
  })

  it('空成员列表不报错', () => {
    const result = memberAvatars([])
    expect(result.shown).toHaveLength(0)
    expect(result.overflow).toBe(0)
  })
})
