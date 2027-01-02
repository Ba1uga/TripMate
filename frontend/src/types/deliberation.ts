export type DeliberationState = 'DRAFT' | 'OPEN' | 'CONCLUDED' | 'ARCHIVED'
export type DeliberationCardState = 'loading' | 'empty' | 'error' | 'ready'
export type VoteChoice = 'FOR' | 'AGAINST' | 'ABSTAIN'

export interface DeliberationDetail { id: number; groupId: number; status: DeliberationState; topic: string; createdBy: number; updatedAt: string }
export interface DeliberationVersion { id: number; versionNo: number; content: string; actorId: number; createdAt: string }
export interface DeliberationVote { id: number; actorId: number; choice: VoteChoice; createdAt: string }
export interface DeliberationRosterVote extends DeliberationVote { actorName?: string; memberName?: string }
export interface DeliberationTopicSnapshot {
  id: number
  name?: string
  topic?: string
  currentVersionId?: number
  currentVersionNo?: number
  totalMembers?: number
  versions?: Array<DeliberationVersion & { votes?: DeliberationRosterVote[]; totalMembers?: number; status?: string }>
}
export interface DeliberationSnapshot extends DeliberationDetail {
  topics?: DeliberationTopicSnapshot[]
}
export interface DeliberationIntentSuggestion { intentId: number; title: string; summary: string; options: string[]; status: 'PENDING' | 'CONFIRMED'; createdAt: string }
export interface DeliberationIntentConfirmation { deliberationId: number; sessionId: number; status: DeliberationState }
