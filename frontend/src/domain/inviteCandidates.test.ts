import { describe, expect, it } from 'vitest'
import { deriveInviteState, filterInviteCandidates, sortInviteCandidates, type InviteCandidate } from './inviteCandidates'

const candidate = (userId: number, name: string, online: boolean): InviteCandidate => ({ userId, name, online })

describe('sortInviteCandidates', () => {
  it('在线好友排在不在线好友前面', () => {
    const result = sortInviteCandidates([candidate(1, 'alice', false), candidate(2, 'bob', true), candidate(3, 'carol', false)])
    expect(result.map((c) => c.userId)).toEqual([2, 1, 3])
  })

  it('同在线状态按名称排序', () => {
    const result = sortInviteCandidates([candidate(3, 'charlie', true), candidate(1, 'alice', true), candidate(2, 'bob', true)])
    expect(result.map((c) => c.name)).toEqual(['alice', 'bob', 'charlie'])
  })

  it('不改变原数组', () => {
    const input = [candidate(2, 'bob', true), candidate(1, 'alice', false)]
    sortInviteCandidates(input)
    expect(input.map((c) => c.userId)).toEqual([2, 1])
  })
})

describe('deriveInviteState', () => {
  it('成员显示为已在活动中', () => {
    expect(deriveInviteState(5, new Set([5, 6]), new Set())).toBe('member')
  })

  it('待处理邀请显示为等待接受', () => {
    expect(deriveInviteState(5, new Set(), new Set([5]))).toBe('pending')
  })

  it('其余显示为可邀请', () => {
    expect(deriveInviteState(5, new Set(), new Set())).toBe('invite')
  })

  it('成员状态优先于待处理状态', () => {
    expect(deriveInviteState(5, new Set([5]), new Set([5]))).toBe('member')
  })
})

describe('filterInviteCandidates', () => {
  const list = [candidate(1, 'Alice', true), candidate(2, 'bob', false), candidate(3, '林小满', true)]

  it('空查询返回全部', () => {
    expect(filterInviteCandidates(list, '')).toHaveLength(3)
  })

  it('按子串匹配', () => {
    expect(filterInviteCandidates(list, 'ali').map((c) => c.name)).toEqual(['Alice'])
  })

  it('匹配不区分大小写', () => {
    expect(filterInviteCandidates(list, 'ALICE').map((c) => c.name)).toEqual(['Alice'])
  })

  it('支持中文子串', () => {
    expect(filterInviteCandidates(list, '林').map((c) => c.name)).toEqual(['林小满'])
  })
})
