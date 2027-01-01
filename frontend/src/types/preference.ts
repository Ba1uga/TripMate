/** JSON-compatible value used by the backend's JsonNode fields. */
export type PreferenceJsonValue = unknown

/** Request body for PUT /api/v1/groups/{groupId}/preferences/me. */
export interface GroupPreferenceInput {
  budgetMax: number | null
  interests: PreferenceJsonValue[]
  indoorOutdoor: string | null
  consumptionPreference: string | null
  atmospherePreferences: PreferenceJsonValue[]
  maxDistanceKm: number | null
  preferredTimeSlots: string[]
  dislikedActivities: PreferenceJsonValue[]
  availableTimeSlots: string[]
  cuisinePreferences: string[]
  cannotEat: string[]
  dislikedFoods: string[]
  dietaryScene: string | null
  preferenceWeights: PreferenceJsonValue | null
}

/** Current user's preference detail returned by GET/PUT .../preferences/me. */
export interface GroupPreferenceDetail extends GroupPreferenceInput {
  groupId: number
  userId: number
}

/** Privacy-safe aggregate returned by GET .../preferences/summary. */
export interface GroupPreferenceSummary {
  groupId: number
  memberCount: number
  submittedCount: number
  sensitiveConstraintMemberCount?: number
  conflictCategories: string[]
  members?: GroupPreferenceMemberDetail[]
}

/** Privacy-safe member detail; excludes budget, distance, and dietary restrictions. */
export interface GroupPreferenceMemberDetail {
  userId: number
  nickname: string | null
  interests: PreferenceJsonValue[]
  indoorOutdoor: string
  atmospherePreferences: PreferenceJsonValue[]
  preferredTimeSlots: string[]
  dislikedActivities: PreferenceJsonValue[]
  availableTimeSlots: string[]
  cuisinePreferences: string[]
}
