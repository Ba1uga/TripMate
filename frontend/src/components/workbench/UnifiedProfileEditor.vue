<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { groupApi } from '../../services/groupApi'
import type { GroupDemand, GroupDemandInput, GroupDetail } from '../../types/group'

const props = defineProps<{ detail: GroupDetail; demand: GroupDemand | null; open: boolean }>()
const emit = defineEmits<{ close: []; saved: []; toast: [message: string] }>()
const city = ref('')
const date = ref('')
const demandDraft = ref<GroupDemandInput | null>(null)
const areas = ref('')
const participants = ref('')
const slots = ref('')
const saving = ref(false)
const status = ref('')
const error = ref('')
const baseline = ref('')

const snapshot = computed(() => JSON.stringify({ city: city.value, date: date.value, demand: demandDraft.value, areas: areas.value, participants: participants.value, slots: slots.value }))
const dirty = computed(() => props.open && snapshot.value !== baseline.value)

function reset() {
  city.value = props.detail.targetCity || ''
  date.value = props.detail.travelDate || ''
  demandDraft.value = props.demand ? JSON.parse(JSON.stringify(props.demand)) as GroupDemandInput : null
  areas.value = props.demand?.activityAreas.join(', ') || ''
  participants.value = props.demand?.participantIds.join(', ') || ''
  slots.value = props.demand ? JSON.stringify(props.demand.availableTimeSlots, null, 2) : '[]'
  status.value = ''
  error.value = ''
  baseline.value = snapshot.value
}
watch(() => props.open, (open) => { if (open) reset() }, { immediate: true })

function leave() {
  if (dirty.value && !window.confirm('还有未保存的修改，确定离开吗？')) return
  emit('close')
}

defineExpose({ leave })

async function save() {
  if (saving.value) return
  saving.value = true
  status.value = '正在保存…'
  error.value = ''
  let planSaved = false
  try {
    let parsedSlots: unknown = null
    if (demandDraft.value) {
      try { parsedSlots = JSON.parse(slots.value) } catch { error.value = '可用时间段必须是有效 JSON'; status.value = ''; return }
      if (!Array.isArray(parsedSlots)) { error.value = '可用时间段必须是 JSON 数组'; status.value = ''; return }
      demandDraft.value.availableTimeSlots = parsedSlots as Array<Record<string, unknown>>
      demandDraft.value.activityAreas = areas.value.split(',').map((v) => v.trim()).filter(Boolean)
      demandDraft.value.participantIds = participants.value.split(',').map((v) => Number(v.trim())).filter((v) => Number.isInteger(v) && v > 0)
    }
    await groupApi.update(props.detail.id, { targetCity: city.value.trim() || null, travelDate: date.value || null })
    planSaved = true
    if (demandDraft.value) {
      await groupApi.updateDemand(props.detail.id, demandDraft.value)
    }
    status.value = '资料已保存'
    baseline.value = snapshot.value
    emit('saved')
    emit('toast', '活动资料已更新')
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : '保存失败，请重试'
    status.value = planSaved ? '计划已保存，公共需求未保存；草稿已保留，可重试。' : ''
  } finally { saving.value = false }
}

function beforeUnload(event: BeforeUnloadEvent) { if (dirty.value) { event.preventDefault(); event.returnValue = '' } }
onMounted(() => window.addEventListener('beforeunload', beforeUnload))
onBeforeUnmount(() => window.removeEventListener('beforeunload', beforeUnload))
</script>

<template>
  <Teleport to="body">
    <div v-if="open" class="profile-editor-scrim" @click.self="leave">
      <section class="profile-editor" role="dialog" aria-modal="true" aria-labelledby="profile-editor-title">
        <header><div><p class="profile-editor__eyebrow">ACTIVITY PROFILE</p><h2 id="profile-editor-title">编辑活动资料</h2></div><button type="button" aria-label="关闭" @click="leave">×</button></header>
        <p class="profile-editor__sub">统一更新行程概要、出发条件与预算限制。</p>
        <form @submit.prevent="save">
          <fieldset><legend>行程概要</legend><label>目的地<input v-model="city" maxlength="100" placeholder="例如：厦门"></label><label>出行日期<input v-model="date" type="date"></label></fieldset>
          <fieldset v-if="demandDraft"><legend>出发条件</legend><label>出发地<input v-model="demandDraft.origin.name" required></label><label>出行方式<select v-model="demandDraft.travelMode"><option value="WALKING">步行</option><option value="BUS">公交</option><option value="SUBWAY">地铁</option><option value="TAXI">打车</option><option value="DRIVING">自驾</option></select></label><label>计划时长（分钟）<input v-model.number="demandDraft.plannedDurationMin" type="number" min="1" required></label><label>活动区域（逗号分隔）<input v-model="areas"></label><label>可用时间段（JSON）<textarea v-model="slots" rows="3"></textarea></label></fieldset>
          <fieldset v-if="demandDraft"><legend>预算限制</legend><label>最低预算<input v-model.number="demandDraft.budgetMin" type="number" min="0"></label><label>最高预算<input v-model.number="demandDraft.budgetMax" type="number" min="0"></label><label>参与成员 ID（逗号分隔）<input v-model="participants"></label></fieldset>
          <p class="profile-editor__feedback" role="status" aria-live="polite">{{ status }}</p><p v-if="error" class="profile-editor__error" role="alert">{{ error }}</p>
          <footer><button type="button" @click="leave">取消</button><button type="submit" :disabled="saving">{{ saving ? '保存中…' : '保存资料' }}</button></footer>
        </form>
      </section>
    </div>
  </Teleport>
</template>

<style scoped>
.profile-editor-scrim{position:fixed;inset:0;z-index:60;display:grid;place-items:center;padding:20px;background:rgb(25 36 31 / .45)}.profile-editor{width:min(640px,100%);max-height:min(760px,calc(100vh - 40px));overflow:auto;border-radius:12px;padding:24px;background:var(--created-paper,#f7f9f5);color:var(--created-ink,#263b36);box-shadow:0 20px 60px rgb(25 36 31 / .2)}header{display:flex;justify-content:space-between;gap:16px;align-items:flex-start}header h2{margin:0;font:600 25px Georgia,'Noto Serif SC',serif}header button{width:36px;height:36px;border:1px solid var(--created-line);border-radius:6px;background:transparent;font-size:20px}.profile-editor__eyebrow{margin:0 0 8px;color:var(--created-orange-dark);font-size:10px;font-weight:700;letter-spacing:.11em}.profile-editor__sub{margin:8px 0 18px;color:var(--created-muted);font-size:12px}.profile-editor form{display:grid;gap:14px}fieldset{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px;border:0;border-top:1px solid var(--created-line);padding:14px 0 0}legend{grid-column:1/-1;font-size:13px;font-weight:700}label{display:grid;gap:5px;color:var(--created-muted);font-size:11px}input,select,textarea{width:100%;box-sizing:border-box;min-height:36px;border:1px solid var(--created-line);border-radius:5px;padding:7px 9px;background:white;color:inherit;font:inherit}textarea{resize:vertical}.profile-editor__feedback,.profile-editor__error{min-height:18px;margin:0;font-size:11px}.profile-editor__error{color:#ad4f3f}footer{display:flex;justify-content:flex-end;gap:8px}footer button{min-height:38px;border:1px solid var(--created-line);border-radius:6px;padding:0 15px;background:transparent;color:inherit;font-weight:650}footer button:last-child{border-color:var(--created-orange);background:var(--created-orange);color:white}footer button:disabled{opacity:.6}@media(max-width:620px){.profile-editor-scrim{padding:0;place-items:stretch}.profile-editor{max-height:none;border-radius:0;padding:24px 18px}fieldset{grid-template-columns:1fr}footer{position:sticky;bottom:0;padding-top:10px;background:var(--created-paper)}}
</style>
