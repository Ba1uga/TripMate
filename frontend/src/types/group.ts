export interface GroupSummary {
  id: number
  name: string
  targetCity: string | null
  travelDate: string | null
  status: string
  role: string
  memberCount: number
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
}

export interface CreateGroupInput {
  name: string
  targetCity?: string | null
  travelDate?: string | null
}
