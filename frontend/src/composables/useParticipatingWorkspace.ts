import { shallowRef } from 'vue'
import { groupApi } from '../services/groupApi'
import { dayPlanApi } from '../services/dayPlanApi'
import { deliberationApi } from '../services/deliberationApi'

export function useReadResource<T>() {
  const state = shallowRef<{ status: 'idle' | 'loading' } | { status: 'ready'; data: T } | { status: 'error' }>({ status: 'idle' })
  let revision = 0
  function reset() {
    revision++
    state.value = { status: 'idle' }
  }
  async function load(read: () => Promise<T>) {
    const current = ++revision
    state.value = { status: 'loading' }
    try {
      const data = await read()
      if (current === revision) state.value = { status: 'ready', data }
    } catch {
      if (current === revision) state.value = { status: 'error' }
    }
  }
  return { state, load, reset }
}

export function useParticipatingWorkspace(api = {
  list: groupApi.participating, detail: groupApi.detail, discussion: groupApi.discussion,
  demand: groupApi.participatingDemand, deliberations: deliberationApi.list, plan: dayPlanApi.latest,
}) {
  const list = useReadResource<Awaited<ReturnType<typeof api.list>>>()
  const detail = useReadResource<Awaited<ReturnType<typeof api.detail>>>()
  const discussion = useReadResource<Awaited<ReturnType<typeof api.discussion>>>()
  const demand = useReadResource<Awaited<ReturnType<typeof api.demand>>>()
  const deliberations = useReadResource<Awaited<ReturnType<typeof api.deliberations>>>()
  const plan = useReadResource<Awaited<ReturnType<typeof api.plan>>>()
  let selected: number | null = null

  function loadList() {
    return list.load(async () => (await api.list()).filter(({ role, status }) =>
      (role === undefined || role === 'MEMBER') && (status === 'ACTIVE' || status === 'DISSOLVED')))
  }
  function open(id: number | null) {
    selected = id
    for (const resource of [detail, discussion, demand, deliberations, plan]) resource.reset()
    if (id === null) return
    return detail.load(async () => {
      const value = await api.detail(id)
      if (!['ACTIVE', 'DISSOLVED'].includes(value.status) || value.id !== id || value.members.length === 0) throw new Error('活动不可用')
      return value
    }).then(() => {
      if (selected !== id || detail.state.value.status !== 'ready') return
      if (discussion.state.value.status === 'idle') void discussion.load(() => api.discussion(id, 0, 50))
      if (demand.state.value.status === 'idle') void demand.load(() => api.demand(id))
      if (deliberations.state.value.status === 'idle') void deliberations.load(() => api.deliberations(id))
      if (plan.state.value.status === 'idle') void plan.load(() => api.plan(id))
    })
  }
  function loadDiscussion(page: number, size: number) {
    const id = selected
    if (id !== null) return discussion.load(() => api.discussion(id, page, size))
  }
  function retryDemand(id: number) { return demand.load(() => api.demand(id)) }
  function retryDeliberations(id: number) { return deliberations.load(() => api.deliberations(id)) }
  function retryPlan(id: number) { return plan.load(() => api.plan(id)) }
  return { list, detail, discussion, demand, deliberations, plan, loadList, open, loadDiscussion, retryDemand, retryDeliberations, retryPlan }
}
