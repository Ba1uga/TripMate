import { computed, ref } from 'vue'
import { groupApi } from '../services/groupApi'
import type { CreateGroupInput, GroupDemand, GroupDemandInput, GroupDetail, GroupSummary } from '../types/group'

const FALLBACK = '待商定'

// null 或空字符串统一显示「待商定」，城市与日期共用同一约定。
export function displayCity(city: string | null | undefined): string {
  const value = city?.trim()
  return value ? value : FALLBACK
}

export function displayDate(date: string | null | undefined): string {
  if (!date) return FALLBACK
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(date)
  if (match) {
    const year = Number(match[1])
    const month = Number(match[2])
    const day = Number(match[3])
    return `${year}年${month}月${day}日`
  }
  return date
}

export function displayRole(role: string): string {
  return role === 'OWNER' ? '发起人' : '成员'
}

export function useGroups() {
  const groups = ref<GroupSummary[]>([])
  const loading = ref(false)
  const error = ref('')

  const detail = ref<GroupDetail | null>(null)
  const detailLoading = ref(false)
  const detailError = ref('')
  const demand = ref<GroupDemand | null>(null)
  const demandLoading = ref(false)
  const demandError = ref('')
  const demandSaving = ref(false)

  const name = ref('')
  const targetCity = ref('')
  const travelDate = ref('')
  const submitting = ref(false)
  const createError = ref('')

  const canSubmit = computed(() => name.value.trim().length > 0 && !submitting.value)

  async function load() {
    loading.value = true
    error.value = ''
    try {
      groups.value = await groupApi.list()
    } catch (cause) {
      error.value = cause instanceof Error ? cause.message : '活动加载失败'
    } finally {
      loading.value = false
    }
  }

  async function openDetail(groupId: number) {
    // Keep the last successful snapshot visible while a refresh is in flight or fails,
    // so users can recover locally without losing the current activity context.
    detailLoading.value = true
    detailError.value = ''
    demand.value = null
    demandError.value = ''
    try {
      const nextDetail = await groupApi.detail(groupId)
      detail.value = nextDetail
      demandLoading.value = true
      try { demand.value = await groupApi.demand(groupId) } catch (cause) { demandError.value = cause instanceof Error ? cause.message : '公共需求加载失败' }
      finally { demandLoading.value = false }
    } catch (cause) {
      detailError.value = cause instanceof Error ? cause.message : '活动详情加载失败'
    } finally {
      detailLoading.value = false
    }
  }

  async function updateDemand(groupId: number, input: GroupDemandInput): Promise<boolean> {
    demandSaving.value = true
    demandError.value = ''
    try { demand.value = await groupApi.updateDemand(groupId, input); return true }
    catch (cause) { demandError.value = cause instanceof Error ? cause.message : '公共需求保存失败'; return false }
    finally { demandSaving.value = false }
  }

  async function create(): Promise<GroupSummary | null> {
    if (submitting.value) return null
    const trimmedName = name.value.trim()
    if (!trimmedName) {
      createError.value = '请先填写活动名称'
      return null
    }
    submitting.value = true
    createError.value = ''
    try {
      const input: CreateGroupInput = {
        name: trimmedName,
        targetCity: targetCity.value.trim() || null,
        travelDate: travelDate.value || null,
      }
      const created = await groupApi.create(input)
      name.value = ''
      targetCity.value = ''
      travelDate.value = ''
      groups.value = [created, ...groups.value.filter((group) => group.id !== created.id)]
      return created
    } catch (cause) {
      createError.value = cause instanceof Error ? cause.message : '发起活动失败，请稍后再试'
      return null
    } finally {
      submitting.value = false
    }
  }

  async function updatePlan(groupId: number): Promise<boolean> {
    try {
      const updated = await groupApi.update(groupId, { targetCity: targetCity.value.trim() || null, travelDate: travelDate.value || null })
      groups.value = groups.value.map((g) => g.id === updated.id ? updated : g)
      if (detail.value?.id === groupId) detail.value = { ...detail.value, targetCity: updated.targetCity, travelDate: updated.travelDate }
      return true
    } catch (cause) { createError.value = cause instanceof Error ? cause.message : '计划更新失败'; return false }
  }

  function closeDetail() {
    detail.value = null
    detailError.value = ''
  }

  return {
    groups, loading, error,
    detail, detailLoading, detailError, demand, demandLoading, demandError, demandSaving,
    name, targetCity, travelDate, submitting, createError, canSubmit,
    load, openDetail, create, updatePlan, updateDemand, closeDetail,
  }
}
