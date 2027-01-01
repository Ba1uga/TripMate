export type PreferenceStatus = 'ACTIVE' | 'DISSOLVED' | 'FORBIDDEN' | 'ERROR' | (string & {})

export interface PreferenceTimeSlot {
  start: string
  end: string
}

export interface PreferenceDraft {
  budgetMin: number | null
  budgetMax: number | null
  maxDistanceKm: number | null
  timeSlots: PreferenceTimeSlot[]
  cuisines: string[]
  avoidFoods: string[]
}

export interface PreferenceMember {
  id?: number | string
  userId?: number | string
  name?: string
  nickname?: string
  username?: string
  avatarUrl?: string | null
  role?: string
  initial?: string
  isSelf?: boolean
  completed?: boolean
  /** A non-sensitive status line, such as “偏好已提交”。 */
  statusText?: string
  safeDetail?: {
    interests: string[]
    indoorOutdoor: string
    atmospherePreferences: string[]
    preferredTimeSlots: string[]
    dislikedActivities: string[]
    availableTimeSlots: string[]
    cuisinePreferences: string[]
  }
}

export interface PreferenceConflict {
  id: number | string
  label: string
  summary: string
  severity?: 'notice' | 'warning' | 'blocking'
}

export const DEFAULT_PREFERENCE_DRAFT: PreferenceDraft = {
  budgetMin: null,
  budgetMax: null,
  maxDistanceKm: null,
  timeSlots: [{ start: '09:00', end: '12:00' }],
  cuisines: [],
  avoidFoods: [],
}
