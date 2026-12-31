export interface GroupSummary {
  id: number
  name: string
  targetCity: string | null
  travelDate: string | null
  status: string
  role: string
  memberCount: number
}

export interface ParticipatingGroupSummary extends Omit<GroupSummary, 'role'> {
  role?: string
  ownerName: string | null
}

export interface GroupMember {
  userId: number
  username: string
  nickname: string
  avatarUrl: string | null
  role: string
  joinedAt: string
}

export interface GroupDetail {
  id: number
  name: string
  targetCity: string | null
  travelDate: string | null
  status: string
  createdAt: string
  updatedAt: string
  members: GroupMember[]
  discussion: DiscussionPage
}

export interface GroupDemand {
  groupId: number
  version: number
  origin: { name: string; longitude: number; latitude: number }
  availableTimeSlots: Array<Record<string, unknown>>
  activityAreas: string[]
  travelMode: 'WALKING' | 'BUS' | 'SUBWAY' | 'TAXI' | 'DRIVING'
  plannedDurationMin: number
  budgetMin: number | null
  budgetMax: number | null
  participantIds: number[]
}

export type GroupDemandInput = Omit<GroupDemand, 'groupId'>

export interface DiscussionPage {
  items: Array<{ id:number; groupId:number; senderId:number; content:string; clientMessageId:string; createdAt:string }>
  page: number
  size: number
  total: number
  hasNext: boolean
}

export interface CreateGroupInput {
  name: string
  targetCity?: string | null
  travelDate?: string | null
}

export interface GroupInvitation {
  id: number
  groupId: number
  inviterId: number
  inviteeId: number
  status: string
  createdAt: string
  respondedAt: string | null
}
