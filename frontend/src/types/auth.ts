export type AuthMode = 'password' | 'code' | 'signup' | 'reset'
export type ResetStep = 0 | 1

export interface User {
  id?: number
  username?: string
  nickname?: string
  avatarUrl?: string
  status?: string
}

export interface Authenticated {
  token: string
  tokenType?: string
  user: User
}

export interface ApiEnvelope<T> {
  code: number
  message: string
  data: T | null
}
