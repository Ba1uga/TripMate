import type { GroupSummary } from '../types/group'

export type ActivityStage = 'draft' | 'coBuilding' | 'planFormed'
export type StageFilter = 'all' | ActivityStage
export type ActivitySort = 'recent' | 'created'

export const STAGE_LABELS: Record<ActivityStage, string> = {
  draft: '草稿',
  coBuilding: '共建中',
  planFormed: '已形成计划',
}

export const STAGE_FILTERS: Array<{ key: StageFilter; label: string }> = [
  { key: 'all', label: '全部' },
  { key: 'draft', label: '草稿' },
  { key: 'coBuilding', label: '共建中' },
  { key: 'planFormed', label: '已形成计划' },
]

export function hasCity(group: Pick<GroupSummary, 'targetCity'>): boolean {
  return Boolean(group.targetCity && group.targetCity.trim())
}

export function hasDate(group: Pick<GroupSummary, 'travelDate'>): boolean {
  return Boolean(group.travelDate)
}

// 阶段含义（已约定）：城市与日期齐备 = 已形成计划；两者皆空且仅发起人 = 草稿；其余 = 共建中。
export function deriveStage(group: Pick<GroupSummary, 'targetCity' | 'travelDate' | 'memberCount'>): ActivityStage {
  const city = hasCity(group)
  const date = hasDate(group)
  if (city && date) return 'planFormed'
  if (!city && !date && group.memberCount <= 1) return 'draft'
  return 'coBuilding'
}

// 准备度按约定阶段推进（1 草稿 / 2 共建中 / 3 已形成计划），不按任意字段数量伪造百分比。
export const STAGE_TOTAL = 3

export function stageProgress(stage: ActivityStage): number {
  return ({ draft: 1, coBuilding: 2, planFormed: 3 } as const)[stage]
}

export function filterGroups(groups: GroupSummary[], filter: StageFilter): GroupSummary[] {
  if (filter === 'all') return groups
  return groups.filter((group) => deriveStage(group) === filter)
}

// 最近更新：后端列表已按 updated_at DESC, id DESC 返回，保持原序即「最近更新」。
// 创建时间：列表摘要不含 createdAt，以自增 id 升序作为创建先后代理（identity 单调递增）。
export function sortGroups(groups: GroupSummary[], sort: ActivitySort): GroupSummary[] {
  if (sort === 'recent') return groups
  return [...groups].sort((a, b) => a.id - b.id)
}
