import { describe, expect, it } from 'vitest'
import {
  allPrerequisitesResolved,
  canConfirmDayPlan,
  detectConflicts,
  deriveDayVoteStatus,
  detectBudgetConflict,
  detectRouteConflicts,
  detectTimeConflicts,
  publishBlockReason,
  type DayOverview,
  type DayTopicState,
} from './dayPlan'

const resolvedTopics: DayTopicState[] = [
  { type: 'PLACE', status: 'RESOLVED' },
  { type: 'DINING', status: 'RESOLVED' },
  { type: 'ACTIVITY', status: 'RESOLVED' },
]
const overview: DayOverview = {
  budgetMax: 100,
  maxDistanceKm: 2,
  items: [
    { id: 'place', topicType: 'PLACE', title: '鼓浪屿', timeSlot: { startMin: 540, endMin: 720 }, cost: 60, location: { longitude: 118.07, latitude: 24.45 } },
    { id: 'activity', topicType: 'ACTIVITY', title: '环岛骑行', timeSlot: { startMin: 680, endMin: 800 }, cost: 50, location: { longitude: 118.15, latitude: 24.48 } },
  ],
}

describe('dayPlan prerequisites and conflicts', () => {
  it('requires all three topics resolved', () => {
    expect(allPrerequisitesResolved(resolvedTopics)).toBe(true)
    expect(allPrerequisitesResolved(resolvedTopics.slice(0, 2))).toBe(false)
    expect(allPrerequisitesResolved([{ ...resolvedTopics[0], status: 'SKIPPED' }, ...resolvedTopics.slice(1)])).toBe(false)
  })

  it('detects overlapping time slots', () => {
    expect(detectTimeConflicts(overview.items)).toHaveLength(1)
    expect(detectTimeConflicts(overview.items)[0].kind).toBe('TIME')
  })

  it('detects budget overrun', () => {
    expect(detectBudgetConflict(overview)?.kind).toBe('BUDGET')
    expect(detectConflicts(overview).map((item) => item.kind)).toEqual(['TIME', 'BUDGET', 'ROUTE'])
  })

  it('detects route distance over configured limit', () => {
    expect(detectRouteConflicts(overview)).toHaveLength(1)
  })
})

describe('dayPlan vote gate', () => {
  it('is voting until every member votes for', () => {
    expect(deriveDayVoteStatus({ votes: [{ memberId: 1, choice: 'FOR' }], totalMembers: 2 })).toBe('VOTING')
    expect(deriveDayVoteStatus({ votes: [{ memberId: 1, choice: 'FOR' }, { memberId: 2, choice: 'FOR' }], totalMembers: 2 })).toBe('CONFIRMED')
  })

  it('is not passed when a member votes against or concluded without consensus', () => {
    expect(deriveDayVoteStatus({ votes: [{ memberId: 1, choice: 'AGAINST' }], totalMembers: 2 })).toBe('NOT_PASSED')
    expect(deriveDayVoteStatus({ votes: [{ memberId: 1, choice: 'FOR' }], totalMembers: 2, concluded: true })).toBe('NOT_PASSED')
  })

  it('blocks owner from bypassing all-member vote', () => {
    expect(canConfirmDayPlan('VOTING')).toBe(false)
    expect(canConfirmDayPlan('NOT_PASSED')).toBe(false)
    expect(canConfirmDayPlan('CONFIRMED')).toBe(true)
    expect(publishBlockReason('VOTING')).toContain('不能跳过投票')
    expect(publishBlockReason('CONFIRMED')).toBeNull()
  })
})
