export type IntentWorkcardState = 'idle' | 'loading' | 'pending' | 'confirming' | 'started' | 'error'

export interface IntentSuggestion {
  intentId: number
  title: string
  summary: string
  options: string[]
  status: 'PENDING' | 'CONFIRMED'
  createdAt: string
}

export interface IntentConfirmation {
  deliberationId: number
  sessionId: number
  status: 'DRAFT' | 'OPEN' | 'CONCLUDED' | 'ARCHIVED'
}
