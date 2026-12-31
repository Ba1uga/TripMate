// 当天总计划（F10）纯领域模型：三个主要话题、当天总览、冲突检测、全员投票状态与群主发布门禁。
// 这些规则与 UI 无关，可独立测试；后端 tickets 08/09 提供话题、总览与投票数据。

export type DayTopicType = 'PLACE' | 'DINING' | 'ACTIVITY'
export type DayTopicStatus = 'OPEN' | 'RESOLVED' | 'SKIPPED'
export type DayVoteStatus = 'VOTING' | 'NOT_PASSED' | 'CONFIRMED'
export type MemberChoice = 'FOR' | 'AGAINST' | 'ABSTAIN'

export interface DayTopicState {
  type: DayTopicType
  status: DayTopicStatus
  /** 已确认版本或结果的摘要文案，未确认时为空。 */
  summary?: string
}

export interface TimeSlot {
  /** 当天起始分钟（0-1439）。 */
  startMin: number
  endMin: number
}

export interface GeoPoint {
  longitude: number
  latitude: number
}

export interface DayPlanItem {
  id: string
  topicType: DayTopicType
  title: string
  timeSlot: TimeSlot | null
  /** 预估花费（元），未知为 null。 */
  cost: number | null
  location: GeoPoint | null
}

export interface DayOverview {
  items: DayPlanItem[]
  /** 群组预算上限（元），未知为 null。 */
  budgetMax: number | null
  /** 单程/相邻距离上限（km），未知为 null。 */
  maxDistanceKm: number | null
}

export interface DayMemberVote {
  memberId: number
  choice: MemberChoice
}

export interface DayVote {
  votes: DayMemberVote[]
  totalMembers: number
  /** 投票是否已结束（由服务端决定），缺省 false。 */
  concluded?: boolean
}

export type ConflictKind = 'TIME' | 'BUDGET' | 'ROUTE'

export interface DayConflict {
  kind: ConflictKind
  message: string
  itemIds: string[]
}

export const DAY_TOPICS: ReadonlyArray<{ type: DayTopicType; label: string; order: number }> = [
  { type: 'PLACE', label: '地点', order: 0 },
  { type: 'DINING', label: '餐饮', order: 1 },
  { type: 'ACTIVITY', label: '活动', order: 2 },
]

export const DAY_TOPIC_LABELS: Record<DayTopicType, string> = {
  PLACE: '地点',
  DINING: '餐饮',
  ACTIVITY: '活动',
}

// --- 前置话题 ---

export function isPrerequisiteResolved(topic: DayTopicState): boolean {
  return topic.status === 'RESOLVED'
}

/** 只有地点、餐饮、活动三个主要话题全部 RESOLVED，才允许生成当天总览。 */
export function allPrerequisitesResolved(topics: readonly DayTopicState[]): boolean {
  const byType = new Map(topics.map((topic) => [topic.type, topic]))
  return DAY_TOPICS.every(({ type }) => {
    const topic = byType.get(type)
    return Boolean(topic && isPrerequisiteResolved(topic))
  })
}

// --- 冲突检测 ---

export function timeSlotsOverlap(a: TimeSlot, b: TimeSlot): boolean {
  return a.startMin < b.endMin && b.startMin < a.endMin
}

/** 任意两个时间重叠的安排视为时间冲突。 */
export function detectTimeConflicts(items: readonly DayPlanItem[]): DayConflict[] {
  const conflicts: DayConflict[] = []
  const withSlots = items.filter((item) => item.timeSlot !== null)
  for (let i = 0; i < withSlots.length; i += 1) {
    for (let j = i + 1; j < withSlots.length; j += 1) {
      const a = withSlots[i]
      const b = withSlots[j]
      if (a.timeSlot && b.timeSlot && timeSlotsOverlap(a.timeSlot, b.timeSlot)) {
        conflicts.push({
          kind: 'TIME',
          message: `${a.title} 与 ${b.title} 时间重叠`,
          itemIds: [a.id, b.id],
        })
      }
    }
  }
  return conflicts
}

/** 合计花费超过群组预算上限视为预算冲突。 */
export function detectBudgetConflict(overview: DayOverview): DayConflict | null {
  if (overview.budgetMax === null) return null
  const priced = overview.items.filter((item) => item.cost !== null)
  const total = priced.reduce((sum, item) => sum + (item.cost ?? 0), 0)
  if (total > overview.budgetMax) {
    return {
      kind: 'BUDGET',
      message: `合计花费 ${total} 元，超出预算上限 ${overview.budgetMax} 元`,
      itemIds: priced.map((item) => item.id),
    }
  }
  return null
}

const EARTH_RADIUS_KM = 6371

function toRadians(deg: number): number {
  return (deg * Math.PI) / 180
}

/** 两点间 Haversine 直线距离（km）。 */
export function haversineKm(a: GeoPoint, b: GeoPoint): number {
  const dLat = toRadians(b.latitude - a.latitude)
  const dLon = toRadians(b.longitude - a.longitude)
  const lat1 = toRadians(a.latitude)
  const lat2 = toRadians(b.latitude)
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLon / 2) ** 2
  return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(h))
}

/** 任意两个地点距离超过单程上限视为路线冲突。 */
export function detectRouteConflicts(overview: DayOverview): DayConflict[] {
  const conflicts: DayConflict[] = []
  const located = overview.items.filter((item) => item.location !== null)
  const limit = overview.maxDistanceKm
  for (let i = 0; i < located.length; i += 1) {
    for (let j = i + 1; j < located.length; j += 1) {
      const a = located[i]
      const b = located[j]
      if (a.location && b.location) {
        const distance = haversineKm(a.location, b.location)
        if (limit !== null && distance > limit) {
          conflicts.push({
            kind: 'ROUTE',
            message: `${a.title} 与 ${b.title} 相距 ${Math.round(distance)} km，超过单程上限 ${limit} km`,
            itemIds: [a.id, b.id],
          })
        }
      }
    }
  }
  return conflicts
}

export function detectConflicts(overview: DayOverview): DayConflict[] {
  const conflicts: DayConflict[] = []
  conflicts.push(...detectTimeConflicts(overview.items))
  const budget = detectBudgetConflict(overview)
  if (budget) conflicts.push(budget)
  conflicts.push(...detectRouteConflicts(overview))
  return conflicts
}

// --- 全员投票状态 ---

/** 任一成员反对即未通过；全体成员赞成即确认；否则仍投票中（已结束仍未一致视为未通过）。 */
export function deriveDayVoteStatus(vote: DayVote): DayVoteStatus {
  const against = vote.votes.filter((item) => item.choice === 'AGAINST').length
  if (against > 0) return 'NOT_PASSED'
  const forCount = vote.votes.filter((item) => item.choice === 'FOR').length
  if (vote.totalMembers > 0 && forCount === vote.totalMembers) return 'CONFIRMED'
  return vote.concluded ? 'NOT_PASSED' : 'VOTING'
}

export const DAY_VOTE_LABELS: Record<DayVoteStatus, string> = {
  VOTING: '投票中',
  NOT_PASSED: '未通过',
  CONFIRMED: '已确认',
}

export function voteProgress(vote: DayVote): { voted: number; total: number } {
  return { voted: vote.votes.length, total: vote.totalMembers }
}

// --- 群主发布门禁 ---

/** 只有全员投票通过后才允许发布当天计划；群主不能跳过投票。 */
export function canConfirmDayPlan(status: DayVoteStatus): boolean {
  return status === 'CONFIRMED'
}

/** 发布按钮不可用时的原因；可发布时返回 null。 */
export function publishBlockReason(status: DayVoteStatus): string | null {
  if (status === 'CONFIRMED') return null
  if (status === 'NOT_PASSED') return '全员投票未通过，需重新讨论后再确认'
  return '需等待全体成员投票通过，群主不能跳过投票'
}
