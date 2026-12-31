import { describe, expect, it, vi } from 'vitest'
import { useParticipatingWorkspace } from './useParticipatingWorkspace'
import type { GroupDemand, GroupDetail, ParticipatingGroupSummary } from '../types/group'

const summary = (id: number, role = 'MEMBER', status = 'ACTIVE'): ParticipatingGroupSummary => ({
  id, name: `活动 ${id}`, targetCity: null, travelDate: null, status, role, memberCount: 1, ownerName: '群主',
})
const detail = (id: number, status = 'ACTIVE'): GroupDetail => ({
  id, name: `活动 ${id}`, targetCity: null, travelDate: null, status, createdAt: '', updatedAt: '',
  members: [{ userId: 1, username: 'user', nickname: '成员', avatarUrl: null, role: 'MEMBER', joinedAt: '' }],
  discussion: { items: [], page: 0, size: 50, total: 0, hasNext: false },
})
const demand: GroupDemand = {
  groupId: 1, version: 1, origin: { name: '上海', longitude: 121.4, latitude: 31.2 },
  availableTimeSlots: [], activityAreas: [], travelMode: 'SUBWAY', plannedDurationMin: 120,
  budgetMin: null, budgetMax: null, participantIds: [1],
}

describe('useParticipatingWorkspace', () => {
  it('保留 MEMBER 的 ACTIVE 与 DISSOLVED 活动并独立加载详情区块', async () => {
    const calls: string[] = []
    const api = {
      list: vi.fn(async () => [summary(1), summary(2, 'OWNER'), summary(3, 'MEMBER', 'DISSOLVED'), summary(5, 'MEMBER', 'ARCHIVED'), { ...summary(4), role: undefined }]),
      detail: vi.fn(async (id: number) => detail(id)),
      discussion: vi.fn(async () => { calls.push('discussion'); return detail(1).discussion }),
      demand: vi.fn(async () => { calls.push('demand'); return demand }),
      deliberations: vi.fn(async () => { calls.push('deliberations'); return [] }),
      plan: vi.fn(async () => { calls.push('plan'); return null }),
    }
    const workspace = useParticipatingWorkspace(api)
    await workspace.loadList()
    expect(workspace.list.state.value).toMatchObject({ status: 'ready', data: [summary(1), summary(3, 'MEMBER', 'DISSOLVED'), { ...summary(4), role: undefined }] })
    await workspace.open(1)
    await vi.waitFor(() => expect(calls).toHaveLength(4))
    expect(workspace.detail.state.value).toMatchObject({ status: 'ready', data: { id: 1 } })
  })

  it('ignores late responses after a different activity is opened', async () => {
    let finishFirst!: (value: GroupDetail) => void
    const api = {
      list: vi.fn(async () => [summary(1), summary(2)]),
      detail: vi.fn((id: number) => id === 1 ? new Promise<GroupDetail>((resolve) => { finishFirst = resolve }) : Promise.resolve(detail(2))),
      discussion: vi.fn(async () => detail(2).discussion),
      demand: vi.fn(async () => demand),
      deliberations: vi.fn(async () => []),
      plan: vi.fn(async () => null),
    }
    const workspace = useParticipatingWorkspace(api)
    void workspace.open(1)
    await workspace.open(2)
    finishFirst(detail(1))
    await Promise.resolve()
    expect(workspace.detail.state.value).toMatchObject({ status: 'ready', data: { id: 2 } })
  })

  it('allows a dissolved member to read historical detail sections', async () => {
    const calls: string[] = []
    const api = {
      list: vi.fn(async () => [summary(3, 'MEMBER', 'DISSOLVED')]),
      detail: vi.fn(async (id: number) => detail(id, 'DISSOLVED')),
      discussion: vi.fn(async () => { calls.push('discussion'); return detail(3).discussion }),
      demand: vi.fn(async () => { calls.push('demand'); return demand }),
      deliberations: vi.fn(async () => { calls.push('deliberations'); return [] }),
      plan: vi.fn(async () => { calls.push('plan'); return null }),
    }
    const workspace = useParticipatingWorkspace(api)
    await workspace.loadList()
    await workspace.open(3)
    await vi.waitFor(() => expect(calls).toHaveLength(4))
    expect(workspace.list.state.value).toMatchObject({ status: 'ready', data: [summary(3, 'MEMBER', 'DISSOLVED')] })
    expect(workspace.detail.state.value).toMatchObject({ status: 'ready', data: { id: 3, status: 'DISSOLVED' } })
    expect(workspace.discussion.state.value.status).toBe('ready')
    expect(workspace.demand.state.value.status).toBe('ready')
    expect(workspace.deliberations.state.value.status).toBe('ready')
    expect(workspace.plan.state.value.status).toBe('ready')
  })

  it('keeps API errors retryable', async () => {
    const api = {
      list: vi.fn().mockRejectedValueOnce(new Error('temporary')).mockResolvedValue([summary(1)]),
      detail: vi.fn(async (id: number) => detail(id)),
      discussion: vi.fn(async () => detail(1).discussion),
      demand: vi.fn(async () => demand),
      deliberations: vi.fn(async () => []),
      plan: vi.fn(async () => null),
    }
    const workspace = useParticipatingWorkspace(api)
    await workspace.loadList()
    expect(workspace.list.state.value.status).toBe('error')
    await workspace.loadList()
    expect(workspace.list.state.value).toMatchObject({ status: 'ready', data: [summary(1)] })
  })
})
