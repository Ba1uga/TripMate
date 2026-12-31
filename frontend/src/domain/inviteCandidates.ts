export interface InviteCandidate {
  userId: number
  name: string
  online: boolean
}

export type InviteState = 'member' | 'pending' | 'invite'

/** 在线优先，同在线状态按名称升序；不修改原数组。 */
export function sortInviteCandidates(candidates: InviteCandidate[]): InviteCandidate[] {
  return [...candidates].sort((a, b) => {
    if (a.online !== b.online) return a.online ? -1 : 1
    return a.name.localeCompare(b.name)
  })
}

/** 成员优先于待处理，其余视为可邀请。 */
export function deriveInviteState(
  userId: number,
  memberIds: ReadonlySet<number>,
  pendingIds: ReadonlySet<number>,
): InviteState {
  if (memberIds.has(userId)) return 'member'
  if (pendingIds.has(userId)) return 'pending'
  return 'invite'
}

/** 空查询返回全部；否则按名称子串（不区分大小写）过滤。 */
export function filterInviteCandidates(candidates: InviteCandidate[], query: string): InviteCandidate[] {
  const q = query.trim().toLowerCase()
  if (!q) return candidates
  return candidates.filter((c) => c.name.toLowerCase().includes(q))
}
