<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { groupApi } from '../../services/groupApi'
import type { GroupPreferenceDetail, GroupPreferenceInput, GroupPreferenceMemberDetail } from '../../types/preference'
import PersonalPreferences from './PersonalPreferences.vue'
import { DEFAULT_PREFERENCE_DRAFT, type PreferenceConflict, type PreferenceDraft, type PreferenceMember, type PreferenceStatus } from './preferenceTypes'

const props = withDefaults(defineProps<{
  groupId?: number | null
  currentUserId?: number | null
  status?: PreferenceStatus
  members?: PreferenceMember[]
  modelValue?: PreferenceDraft
  submitted?: boolean
  conflicts?: PreferenceConflict[]
  readonly?: boolean
  sensitiveVisible?: boolean
}>(), { groupId: null, currentUserId: null, status: 'ACTIVE', members: () => [], modelValue: () => ({ ...DEFAULT_PREFERENCE_DRAFT, timeSlots: [{ ...DEFAULT_PREFERENCE_DRAFT.timeSlots[0] }] }), submitted: false, conflicts: () => [], readonly: false, sensitiveVisible: true })

const emit = defineEmits<{ 'update:modelValue': [value: PreferenceDraft]; save: [payload: { groupId: number | null; userId: number | null; value: PreferenceDraft }]; cancel: [] }>()
const draft = ref<PreferenceDraft>(clone(props.modelValue))
const submitted = ref(props.submitted)
const conflicts = ref<PreferenceConflict[]>([...props.conflicts])
const safeMembers = ref<GroupPreferenceMemberDetail[]>([])
const loading = ref(false)
const locked = computed(() => props.readonly || props.status !== 'ACTIVE')
const members = computed<PreferenceMember[]>(() => props.members.map((member) => {
  const detail = safeMembers.value.find((item) => item.userId === member.userId)
  return { ...member, completed: member.completed || (member.userId === props.currentUserId && submitted.value), safeDetail: detail ? {
    interests: detail.interests.filter((item: unknown): item is string => typeof item === 'string'),
    indoorOutdoor: detail.indoorOutdoor,
    atmospherePreferences: detail.atmospherePreferences.filter((item: unknown): item is string => typeof item === 'string'),
    preferredTimeSlots: detail.preferredTimeSlots,
    dislikedActivities: detail.dislikedActivities.filter((item: unknown): item is string => typeof item === 'string'),
    availableTimeSlots: detail.availableTimeSlots,
    cuisinePreferences: detail.cuisinePreferences,
  } : undefined }
}))

function clone(value: PreferenceDraft): PreferenceDraft { return { budgetMin: value.budgetMin ?? null, budgetMax: value.budgetMax ?? null, maxDistanceKm: value.maxDistanceKm ?? null, timeSlots: (value.timeSlots?.length ? value.timeSlots : DEFAULT_PREFERENCE_DRAFT.timeSlots).map((slot) => ({ ...slot })), cuisines: [...(value.cuisines || [])], avoidFoods: [...(value.avoidFoods || [])] } }
function slots(detail: GroupPreferenceDetail): Array<{ start: string; end: string }> { return detail.availableTimeSlots.map((value) => { const [start, end] = value.split('-'); return { start: start || '09:00', end: end || '12:00' } }) }
function toInput(value: PreferenceDraft): GroupPreferenceInput { return { budgetMax: value.budgetMax, interests: [], indoorOutdoor: 'ANY', consumptionPreference: 'MODERATE', atmospherePreferences: [], maxDistanceKm: value.maxDistanceKm, preferredTimeSlots: [], dislikedActivities: [], availableTimeSlots: value.timeSlots.map((slot) => `${slot.start}-${slot.end}`), cuisinePreferences: value.cuisines, cannotEat: [], dislikedFoods: value.avoidFoods, dietaryScene: 'NONE', preferenceWeights: null } }
function fromDetail(detail: GroupPreferenceDetail): PreferenceDraft { return { budgetMin: null, budgetMax: detail.budgetMax, maxDistanceKm: detail.maxDistanceKm, timeSlots: slots(detail), cuisines: detail.cuisinePreferences, avoidFoods: [...detail.cannotEat, ...detail.dislikedFoods] } }
async function load() { if (!props.groupId) return; loading.value = true; try { const [detail, summary] = await Promise.all([groupApi.preference(props.groupId), groupApi.preferenceSummary(props.groupId)]); draft.value = fromDetail(detail); submitted.value = detail.availableTimeSlots.length > 0; safeMembers.value = summary.members || []; conflicts.value = summary.conflictCategories.map((key, index) => ({ id: `${key}-${index}`, label: key === 'INDOOR_OUTDOOR' ? '室内 / 室外取向不一致' : '消费档位不一致', summary: '系统仅展示冲突汇总，不展示成员敏感值。', severity: 'notice' })) } catch { /* keep the editable draft; parent can show its own resource state */ } finally { loading.value = false } }
async function save(value: PreferenceDraft) { if (locked.value || !props.groupId) return; draft.value = clone(value); emit('update:modelValue', draft.value); try { await groupApi.updatePreference(props.groupId, toInput(draft.value)); submitted.value = true; await load(); emit('save', { groupId: props.groupId, userId: props.currentUserId, value: draft.value }) } catch { emit('save', { groupId: props.groupId, userId: props.currentUserId, value: draft.value }) } }
function updateDraft(value: PreferenceDraft) { draft.value = clone(value); emit('update:modelValue', draft.value) }
watch(() => props.groupId, () => { void load() })
watch(() => props.modelValue, (value) => { if (value) draft.value = clone(value) }, { deep: true })
onMounted(() => { void load() })
</script>

<template>
  <div class="preference-workspace" :aria-busy="loading ? 'true' : 'false'">
    <PersonalPreferences :model-value="draft" :members="members" :conflicts="conflicts" :status="props.status" :readonly="locked" :submitted="submitted" :sensitive-visible="props.sensitiveVisible" @update:model-value="updateDraft" @save="save" @cancel="emit('cancel')" />
  </div>
</template>
