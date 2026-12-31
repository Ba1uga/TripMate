export interface ChatMessage {
  id: number
  senderId: number | null
  content: string
  createdAt: string
}

/** 按时间升序排列；时间无法解析时按 id 升序兜底；不修改原数组。 */
export function orderMessages(messages: ChatMessage[]): ChatMessage[] {
  return [...messages].sort((a, b) => {
    const ta = Date.parse(a.createdAt)
    const tb = Date.parse(b.createdAt)
    if (Number.isNaN(ta) && Number.isNaN(tb)) return a.id - b.id
    if (Number.isNaN(ta)) return 1
    if (Number.isNaN(tb)) return -1
    return ta - tb
  })
}

export interface MemberDisplay {
  nickname?: string | null
  username?: string
}

/** 发送者名称：昵称 > 用户名 > 「成员」；系统消息（senderId 为 null）显示「系统」。 */
export function messageSenderName(
  senderId: number | null,
  membersById: ReadonlyMap<number, MemberDisplay>,
): string {
  if (senderId === null) return '系统'
  const member = membersById.get(senderId)
  if (!member) return '成员'
  return member.nickname || member.username || '成员'
}

function pad(n: number): string {
  return String(n).padStart(2, '0')
}

/** 当天 HH:mm；昨天「昨天 HH:mm」；同年「M月D日 HH:mm」；跨年「YYYY年M月D日 HH:mm」；解析失败返回空串。 */
export function formatMessageTime(value: string, now: Date = new Date()): string {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  const hm = `${pad(date.getHours())}:${pad(date.getMinutes())}`
  const startOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime()
  const startOfThat = new Date(date.getFullYear(), date.getMonth(), date.getDate()).getTime()
  const dayDiff = Math.round((startOfToday - startOfThat) / 86400000)
  if (dayDiff === 0) return hm
  if (dayDiff === 1) return `昨天 ${hm}`
  if (date.getFullYear() === now.getFullYear()) return `${date.getMonth() + 1}月${date.getDate()}日 ${hm}`
  return `${date.getFullYear()}年${date.getMonth() + 1}月${date.getDate()}日 ${hm}`
}
