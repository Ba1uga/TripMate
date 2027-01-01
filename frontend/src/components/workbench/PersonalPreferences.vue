<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
  DEFAULT_PREFERENCE_DRAFT,
  type PreferenceConflict,
  type PreferenceDraft,
  type PreferenceMember,
  type PreferenceStatus,
  type PreferenceTimeSlot,
} from './preferenceTypes'

const props = withDefaults(defineProps<{
  modelValue?: PreferenceDraft
  members?: PreferenceMember[]
  conflicts?: PreferenceConflict[]
  status?: PreferenceStatus
  readonly?: boolean
  submitted?: boolean
  sensitiveVisible?: boolean
}>(), {
  modelValue: () => ({ ...DEFAULT_PREFERENCE_DRAFT, timeSlots: [{ ...DEFAULT_PREFERENCE_DRAFT.timeSlots[0] }] }),
  members: () => [],
  conflicts: () => [],
  status: 'ACTIVE',
  readonly: false,
  submitted: false,
  sensitiveVisible: true,
})

const emit = defineEmits<{
  'update:modelValue': [value: PreferenceDraft]
  save: [value: PreferenceDraft]
  cancel: []
}>()

function clone(value: PreferenceDraft): PreferenceDraft {
  return {
    budgetMin: value.budgetMin ?? null,
    budgetMax: value.budgetMax ?? null,
    maxDistanceKm: value.maxDistanceKm ?? null,
    timeSlots: (value.timeSlots?.length ? value.timeSlots : DEFAULT_PREFERENCE_DRAFT.timeSlots).map((slot) => ({ ...slot })),
    cuisines: [...(value.cuisines || [])],
    avoidFoods: [...(value.avoidFoods || [])],
  }
}

const draft = ref<PreferenceDraft>(clone(props.modelValue))
const editing = ref(false)
const newCuisine = ref('')
const newAvoidFood = ref('')
const cuisineOptions = ['本帮菜', '川菜', '粤菜', '日料', '西餐', '素食']
const avoidOptions = ['香菜', '辣椒', '海鲜', '乳制品']
const timeOptions = Array.from({ length: 48 }, (_, index) => {
  const hour = Math.floor(index / 2).toString().padStart(2, '0')
  const minute = index % 2 ? '30' : '00'
  return `${hour}:${minute}`
})

const isLocked = computed(() => props.readonly || props.status !== 'ACTIVE')
const showSensitive = computed(() => props.sensitiveVisible)
const members = computed(() => props.members.length ? props.members : [{ id: 'self', name: '我', initial: '我', isSelf: true, completed: props.submitted }])
const visibleConflicts = computed(() => props.conflicts.slice(0, 4))
const completedCount = computed(() => members.value.filter((member) => member.completed).length)

watch(() => props.modelValue, (value) => { if (value) draft.value = clone(value) }, { deep: true })

function publish() { emit('update:modelValue', clone(draft.value)) }
function beginEdit() { if (!isLocked.value) editing.value = true }
function cancel() { draft.value = clone(props.modelValue); editing.value = false; emit('cancel') }
function save() { publish(); editing.value = false; emit('save', clone(draft.value)) }
function addTimeSlot() {
  if (draft.value.timeSlots.length >= 3) return
  draft.value.timeSlots.push({ start: '09:00', end: '12:00' }); publish()
}
function removeTimeSlot(index: number) {
  if (draft.value.timeSlots.length <= 1) return
  draft.value.timeSlots.splice(index, 1); publish()
}
function updateSlot(index: number, key: keyof PreferenceTimeSlot, value: string) {
  draft.value.timeSlots[index][key] = value; publish()
}
function toggleChip(key: 'cuisines' | 'avoidFoods', option: string) {
  const values = draft.value[key]
  draft.value[key] = values.includes(option) ? values.filter((item) => item !== option) : [...values, option]
  publish()
}
function addCustomChip(key: 'cuisines' | 'avoidFoods', input: string | { value: string }) {
  const value = (typeof input === 'string' ? input : input.value).trim()
  if (!value) return
  if (!draft.value[key].includes(value)) draft.value[key] = [...draft.value[key], value]
  if (typeof input !== 'string') input.value = ''
  publish()
}
</script>

<template>
  <section class="personal-preferences" aria-labelledby="preferences-title">
    <header class="preferences-heading">
      <div>
        <p class="preferences-kicker">YOUR PREFERENCES</p>
        <h2 id="preferences-title">我的偏好</h2>
        <p class="preferences-lede">只填写会影响这次共同决策的边界，其他信息不必公开。</p>
      </div>
      <div class="preferences-state" :class="{ 'is-complete': submitted }">
        <span class="state-dot" />{{ submitted ? '已提交' : '待填写' }}
      </div>
    </header>

    <div v-if="status === 'DISSOLVED'" class="preferences-banner preferences-banner--muted" role="note"><strong>历史活动 · 只读</strong><span>活动已解散，偏好仅供回看。</span></div>
    <div v-else-if="status === 'FORBIDDEN'" class="preferences-banner preferences-banner--muted" role="note"><strong>暂无查看权限</strong><span>你可以继续查看活动，但不能读取成员偏好。</span></div>
    <div v-else-if="status === 'ERROR'" class="preferences-banner preferences-banner--error" role="alert"><strong>偏好暂时不可用</strong><span>请稍后重试，已填写内容不会被清除。</span></div>

    <div class="preferences-layout">
      <div class="preferences-editor">
        <div class="preference-section">
          <div class="section-heading"><div><span class="section-index">01</span><h3>预算与距离</h3></div><small>仅用于匹配范围</small></div>
          <div v-if="showSensitive" class="field-grid">
            <label><span>预算下限</span><div class="input-with-unit"><input v-model.number="draft.budgetMin" :disabled="isLocked || !editing" type="number" min="0" placeholder="不限" @change="publish"><em>元</em></div></label>
            <label><span>预算上限</span><div class="input-with-unit"><input v-model.number="draft.budgetMax" :disabled="isLocked || !editing" type="number" min="0" placeholder="不限" @change="publish"><em>元 / 人</em></div></label>
            <label class="field-wide"><span>可接受距离</span><div class="input-with-unit"><input v-model.number="draft.maxDistanceKm" :disabled="isLocked || !editing" type="number" min="0" step="0.5" placeholder="不限" @change="publish"><em>公里</em></div></label>
          </div>
          <p v-else class="privacy-summary">预算边界已纳入共同匹配，仅展示冲突提示与汇总结果。</p>
        </div>

        <div class="preference-section">
          <div class="section-heading"><div><span class="section-index">02</span><h3>可出行时间</h3></div><small>最多添加 3 段 · 支持整点 / 半小时</small></div>
          <div class="time-slots">
            <div v-for="(slot, index) in draft.timeSlots" :key="index" class="time-slot">
              <span class="slot-label">时段 {{ index + 1 }}</span>
              <select :value="slot.start" :disabled="isLocked || !editing" aria-label="开始时间" @change="updateSlot(index, 'start', ($event.target as HTMLSelectElement).value)"><option v-for="option in timeOptions" :key="`start-${option}`" :value="option">{{ option }}</option></select>
              <span class="slot-arrow">→</span>
              <select :value="slot.end" :disabled="isLocked || !editing" aria-label="结束时间" @change="updateSlot(index, 'end', ($event.target as HTMLSelectElement).value)"><option v-for="option in timeOptions" :key="`end-${option}`" :value="option">{{ option }}</option></select>
              <button v-if="editing && !isLocked && draft.timeSlots.length > 1" class="slot-remove" type="button" aria-label="删除时间段" @click="removeTimeSlot(index)">×</button>
            </div>
            <button v-if="editing && !isLocked && draft.timeSlots.length < 3" class="add-slot" type="button" @click="addTimeSlot">＋ 添加时间段</button>
          </div>
        </div>

        <div class="preference-section">
          <div class="section-heading"><div><span class="section-index">03</span><h3>饮食偏好</h3></div><small>忌口仅显示冲突提示，不展示具体内容</small></div>
          <div v-if="showSensitive" class="chip-group"><span class="chip-label">想吃的风格</span><div class="chips"><button v-for="option in cuisineOptions" :key="option" type="button" class="choice-chip" :class="{ selected: draft.cuisines.includes(option) }" :disabled="isLocked || !editing" @click="toggleChip('cuisines', option)">{{ option }}</button><span v-for="option in draft.cuisines.filter((item) => !cuisineOptions.includes(item))" :key="option" class="choice-chip custom-chip">{{ option }}</span></div><div v-if="editing && !isLocked" class="custom-chip-input"><input v-model="newCuisine" placeholder="添加其他" @keyup.enter="addCustomChip('cuisines', newCuisine)"><button type="button" @click="addCustomChip('cuisines', newCuisine)">添加</button></div></div>
           <div v-if="showSensitive" class="chip-group"><span class="chip-label">不想遇到</span><div class="chips"><button v-for="option in avoidOptions" :key="option" type="button" class="choice-chip choice-chip--quiet" :class="{ selected: draft.avoidFoods.includes(option) }" :disabled="isLocked || !editing" @click="toggleChip('avoidFoods', option)">{{ option }}</button><span v-for="option in draft.avoidFoods.filter((item) => !avoidOptions.includes(item))" :key="option" class="choice-chip custom-chip">{{ option }}</span></div><div v-if="editing && !isLocked" class="custom-chip-input"><input v-model="newAvoidFood" placeholder="添加其他" @keyup.enter="addCustomChip('avoidFoods', newAvoidFood)"><button type="button" @click="addCustomChip('avoidFoods', newAvoidFood)">添加</button></div></div>
           <p v-else class="privacy-summary">饮食边界已纳入共同匹配，具体忌口不会展示给其他成员。</p>
        </div>

        <div v-if="editing && !isLocked" class="editor-actions"><button type="button" class="button-quiet" @click="cancel">取消</button><button type="button" class="button-primary" @click="save">保存偏好 <span>↗</span></button></div>
        <button v-else-if="!isLocked" type="button" class="button-primary button-edit" @click="beginEdit">{{ submitted ? '更新我的偏好' : '填写我的偏好' }} <span>↗</span></button>
      </div>

      <aside class="preferences-rail">
        <section class="progress-card"><div class="rail-heading"><h3>共同进度</h3><span>{{ completedCount }}/{{ members.length }}</span></div><div class="progress-track"><i :style="{ width: `${members.length ? Math.round(completedCount / members.length * 100) : 0}%` }" /></div><p>完成偏好后，系统才会开始比对共同边界。</p></section>
<section class="members-card"><div class="rail-heading"><h3>同行成员</h3><small>仅显示非敏感偏好</small></div><div class="member-list"><div v-for="member in members" :key="member.id ?? member.userId" class="member-row"><span class="member-avatar">{{ member.initial || (member.name || member.nickname || member.username || '?').slice(0, 1) }}</span><div><strong>{{ member.name || member.nickname || member.username || '成员' }}</strong><small>{{ member.isSelf ? '这是你' : (member.role || '同行成员') }}</small><p v-if="member.safeDetail && member.completed" class="member-safe-detail">{{ member.safeDetail.availableTimeSlots.join('、') || '时间未设置' }} · {{ member.safeDetail.interests.join('、') || '兴趣未设置' }}</p><p v-else-if="member.completed" class="member-safe-detail">已提交非敏感偏好</p></div><span class="member-status" :class="{ done: member.completed }">{{ member.completed ? '已提交' : '待填写' }}</span></div></div></section>
        <section v-if="visibleConflicts.length" class="conflicts-card"><div class="rail-heading"><h3>需要留意</h3><small>汇总提示</small></div><div v-for="conflict in visibleConflicts" :key="conflict.id" class="conflict-row" :class="`is-${conflict.severity || 'notice'}`"><span aria-hidden="true">{{ conflict.severity === 'blocking' ? '!' : '·' }}</span><div><strong>{{ conflict.label }}</strong><p>{{ conflict.summary }}</p></div></div><p class="privacy-note">隐私保护：预算、忌口和讨厌食物不会展示给其他成员。</p></section>
      </aside>
    </div>
  </section>
</template>

<style scoped>
.personal-preferences{--ink:#263b36;--muted:#74817b;--line:#e0e8e0;--paper:#f7f9f5;--green:#35765c;--pale:#eaf2e9;color:var(--ink);background:var(--paper);padding:clamp(22px,3vw,42px);font-family:inherit;min-height:100%;}
.preferences-heading{display:flex;justify-content:space-between;align-items:flex-start;gap:24px;max-width:1160px;margin:0 auto 26px}.preferences-kicker{margin:0 0 8px;color:#718177;font-size:10px;font-weight:750;letter-spacing:1.4px}.preferences-heading h2{margin:0;font-size:30px;line-height:1.15;letter-spacing:-.02em}.preferences-lede{margin:9px 0 0;color:var(--muted);font-size:13px}.preferences-state{display:flex;align-items:center;gap:8px;color:#8a7d6e;font-size:12px;white-space:nowrap}.preferences-state.is-complete{color:var(--green)}.state-dot{width:8px;height:8px;border-radius:50%;background:#b6a99a}.is-complete .state-dot{background:#65a77d}.preferences-banner{display:flex;gap:12px;align-items:center;max-width:1160px;margin:0 auto 20px;padding:12px 14px;border:1px solid var(--line);background:#f1f3ef;font-size:12px}.preferences-banner span{color:var(--muted)}.preferences-banner--error{background:#fbf0e9;border-color:#eed2c2;color:#8f4c32}.preferences-layout{display:grid;grid-template-columns:minmax(0,1fr) 300px;gap:20px;max-width:1160px;margin:auto}.preferences-editor,.preferences-rail section{border:1px solid var(--line);background:#fff}.preferences-editor{padding:0 22px}.preference-section{padding:22px 0;border-bottom:1px solid var(--line)}.preference-section:last-of-type{border-bottom:0}.section-heading,.rail-heading{display:flex;justify-content:space-between;align-items:baseline;gap:14px}.section-heading>div{display:flex;align-items:baseline;gap:10px}.section-heading h3,.rail-heading h3{margin:0;font-size:16px}.section-heading small,.rail-heading small{color:#8b978f;font-size:11px}.section-index{color:#9aab9e;font-size:10px;font-weight:700;letter-spacing:.08em}.field-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:14px;margin-top:18px}.field-grid label{display:grid;gap:7px;color:#69786f;font-size:12px}.field-wide{grid-column:1/-1}.input-with-unit{display:flex;align-items:center;border:1px solid var(--line);background:#fbfcfa}.input-with-unit:focus-within{border-color:#83ac90;box-shadow:0 0 0 3px #e6f0e7}.input-with-unit input{width:100%;min-width:0;border:0;background:transparent;padding:10px 11px;color:var(--ink);font:inherit;outline:0}.input-with-unit em{padding-right:11px;color:#91a098;font-style:normal;font-size:11px;white-space:nowrap}.time-slots{display:grid;gap:9px;margin-top:16px}.time-slot{display:grid;grid-template-columns:58px minmax(88px,1fr) 20px minmax(88px,1fr) 28px;align-items:center;gap:9px}.slot-label{color:#7b8b82;font-size:11px}.time-slot select{border:1px solid var(--line);background:#fbfcfa;padding:9px 8px;color:var(--ink);font:inherit;font-size:12px}.slot-arrow{text-align:center;color:#9aab9e}.slot-remove{width:28px;height:28px;border:0;background:transparent;color:#9a8f83;font-size:18px;cursor:pointer}.add-slot{justify-self:start;border:1px dashed #a7bdad;background:transparent;color:var(--green);padding:8px 11px;font-size:12px;cursor:pointer}.chip-group{display:grid;gap:9px;margin-top:16px}.chip-label{color:#7b8b82;font-size:11px}.chips{display:flex;flex-wrap:wrap;gap:8px}.choice-chip{border:1px solid #cbdacf;border-radius:999px;background:#fbfcfa;color:#476354;padding:7px 11px;font:inherit;font-size:12px;cursor:pointer}.choice-chip.selected{border-color:#68a27b;background:var(--pale);color:#245d43}.choice-chip:disabled{cursor:default;opacity:.8}.choice-chip--quiet.selected{border-color:#c6ab91;background:#f5eee8;color:#775d49}.custom-chip{display:inline-flex;align-items:center;background:#edf2ed}.custom-chip-input{display:flex;max-width:240px;border-bottom:1px solid var(--line)}.custom-chip-input input{min-width:0;flex:1;border:0;padding:7px 2px;background:transparent;outline:0;font:inherit;font-size:12px}.custom-chip-input button{border:0;background:transparent;color:var(--green);font-size:11px;cursor:pointer}.editor-actions{display:flex;justify-content:flex-end;gap:10px;padding:18px 0}.button-primary,.button-quiet{border:0;padding:10px 15px;font:inherit;font-size:12px;cursor:pointer}.button-primary{background:var(--green);color:#f5faf5}.button-primary span{margin-left:8px}.button-quiet{background:transparent;color:#66766d}.button-edit{margin:18px 0}.preferences-rail{display:grid;align-content:start;gap:14px}.preferences-rail section{padding:17px}.rail-heading span{color:var(--green);font-size:13px;font-weight:700}.progress-track{height:6px;margin:13px 0 10px;background:#e9eee9;overflow:hidden}.progress-track i{display:block;height:100%;background:#62a57a;transition:width .25s ease}.progress-card p{margin:0;color:#86938c;font-size:11px;line-height:1.6}.member-list{display:grid;gap:12px;margin-top:15px}.member-row{display:grid;grid-template-columns:30px minmax(0,1fr) auto;align-items:center;gap:9px}.member-avatar{display:grid;place-items:center;width:30px;height:30px;border-radius:50%;background:#e8f0e8;color:#386a51;font-size:11px;font-weight:700}.member-row strong,.member-row small{display:block}.member-row strong{font-size:12px}.member-row small{margin-top:3px;color:#8b978f;font-size:10px}.member-status{color:#988b7e;font-size:10px;white-space:nowrap}.member-status.done{color:var(--green)}.conflicts-card{background:#fcfdfb!important}.conflict-row{display:grid;grid-template-columns:19px 1fr;gap:7px;margin-top:13px}.conflict-row>span{display:grid;place-items:center;width:19px;height:19px;border-radius:50%;background:#e9f0e9;color:var(--green);font-size:12px;font-weight:700}.conflict-row.is-blocking>span{background:#f6e4da;color:#ac5b3e}.conflict-row strong{font-size:12px}.conflict-row p{margin:3px 0 0;color:#7f8d85;font-size:11px;line-height:1.5}.privacy-note{margin:16px 0 0;padding-top:12px;border-top:1px solid var(--line);color:#9a948d;font-size:10px;line-height:1.5}@media(max-width:820px){.preferences-layout{grid-template-columns:1fr}.preferences-rail{grid-template-columns:repeat(2,minmax(0,1fr))}.conflicts-card{grid-column:1/-1}}@media(max-width:560px){.personal-preferences{padding:20px 14px}.preferences-heading{gap:12px}.preferences-heading h2{font-size:26px}.preferences-lede{max-width:28ch}.field-grid{grid-template-columns:1fr}.field-wide{grid-column:auto}.time-slot{grid-template-columns:1fr 1fr 18px 1fr 28px}.slot-label{grid-column:1/-1}.preferences-rail{grid-template-columns:1fr}.conflicts-card{grid-column:auto}.preferences-editor{padding:0 14px}}
</style>
