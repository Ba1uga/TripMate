import type { GroupMember } from '../types/group'

export const DEFAULT_AVATAR_LIMIT = 5

export interface MemberAvatarResult {
  shown: GroupMember[]
  overflow: number
}

/** 把成员列表折叠为「最多展示 max 个头像 + 溢出数」。 */
export function memberAvatars(members: GroupMember[], max: number = DEFAULT_AVATAR_LIMIT): MemberAvatarResult {
  if (members.length <= max) return { shown: [...members], overflow: 0 }
  return { shown: members.slice(0, max), overflow: members.length - max }
}
