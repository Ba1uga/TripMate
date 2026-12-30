export type WorkbenchNavKey = 'home' | 'friends' | 'joined' | 'created' | 'messages' | 'settings'
export interface WorkbenchNavItem { key: WorkbenchNavKey; label: string; unread?: number }
export interface JourneyPhase { label: string; detail: string; state: 'done' | 'current' | 'upcoming' }
export interface JourneyFact { label: string; value: string }
export interface MemberSummary { id: string; name: string; initial: string; role: string; detail: string; state: '已完成' | '进行中'; tone: 'ink' | 'peach' | 'blue' | 'violet' }
export interface JourneySummary { title: string; subtitle: string; status: string; phases: JourneyPhase[]; facts: JourneyFact[]; members: MemberSummary[]; totalPeople: number; completedPeople: number }
export type PendingActionDecision = 'accept' | 'decline' | 'dismiss'
export interface PendingAction { id: string; meta: string; title: string; detail: string; initial: string; tone: 'ink' | 'green' | 'blue'; status: 'pending' | 'done'; decisions?: Array<{ label: string; value: PendingActionDecision; kind: 'accept' | 'decline' }> }
export interface ActivityLogItem { id: string; title: string; detail: string; time: string; tone: 'orange' | 'green' | 'blue' }
export interface WorkbenchSnapshot { user: { name: string; email: string; initial: string }; journey: JourneySummary; actions: PendingAction[]; activity: ActivityLogItem[] }