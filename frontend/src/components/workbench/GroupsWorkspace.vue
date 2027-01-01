<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { displayCity, displayDate, displayRole, useGroups } from '../../composables/useGroups'
import GroupChatPanel from './GroupChatPanel.vue'
import DeliberationIntentWorkcard from './DeliberationIntentWorkcard.vue'
import DayPlanWorkspace from './DayPlanWorkspace.vue'
import ActivityDetailWorkspace from './ActivityDetailWorkspace.vue'
import DetailSummaryHeader from './DetailSummaryHeader.vue'
import FriendInviteDrawer from './FriendInviteDrawer.vue'
import PreferenceWorkspace from './PreferenceWorkspace.vue'
import type { GroupDemandInput, GroupSummary } from '../../types/group'
import {
  deriveStage,
  filterGroups,
  hasCity,
  hasDate,
  sortGroups,
  stageProgress,
  STAGE_FILTERS,
  STAGE_LABELS,
  STAGE_TOTAL,
  type ActivitySort,
  type ActivityStage,
  type StageFilter,
} from '../../domain/activityStage'

const props = defineProps<{ currentUserId: number | null; selectedId?: number | null }>()
const emit = defineEmits<{ toast: [message: string] }>()

const {
  groups,
  loading,
  error,
  detail,
  detailLoading,
  detailError,
  name,
  targetCity,
  travelDate,
  submitting,
  createError,
  canSubmit,
  load,
  openDetail,
  create,
  updatePlan,
  closeDetail,
  demand,
  demandLoading,
  demandError,
  demandSaving,
  updateDemand,
} = useGroups()

const view = ref<'list' | 'detail'>('list')
const drawerOpen = ref(false)
const inviteOpen = ref(false)
const filter = ref<StageFilter>('all')
const sort = ref<ActivitySort>('recent')
const planEditing = ref(false)
const chatMessages = ref<string[]>([])
const activeDeliberation = ref<{ deliberationId: number; sessionId: number } | null>(null)
const mobilePanel = ref<'discussion' | 'deliberation'>('discussion')

const visibleGroups = computed(() => {
  const filtered = filterGroups(groups.value, filter.value)
  return sortGroups(filtered, sort.value)
})

const isOwner = computed(() => Boolean(detail.value && groups.value.find((group) => group.id === detail.value?.id)?.role === 'OWNER'))

const demandForm = ref<GroupDemandInput | null>(null)
const demandTimeSlotsText = ref('')
const demandAreasText = ref('')
const demandParticipantsText = ref('')

function stageOf(group: GroupSummary): ActivityStage {
  return deriveStage(group)
}

function stageLabel(group: GroupSummary): string {
  return STAGE_LABELS[deriveStage(group)]
}

function progressOf(group: GroupSummary): number {
  return stageProgress(deriveStage(group))
}

// 准备度提示：如实列出尚未确定的信息，不伪造百分比。
function readinessText(group: Pick<GroupSummary, 'targetCity' | 'travelDate'>): string {
  const missing: string[] = []
  if (!group.targetCity) missing.push('城市')
  if (!group.travelDate) missing.push('日期')
  if (missing.length) return `待定${missing.join('、')}`
  return '正在和成员一起商量'
}

function planSummary(group: GroupSummary): string {
  return `${displayCity(group.targetCity)} · ${displayDate(group.travelDate)} · ${group.memberCount} 位同行者`
}

async function refreshGroups() {
  await load()
  if (!detail.value) view.value = 'list'
}

function openDrawer() {
  name.value = ''
  targetCity.value = ''
  travelDate.value = ''
  createError.value = ''
  drawerOpen.value = true
}

function closeDrawer() {
  if (submitting.value) return
  drawerOpen.value = false
}

async function onCreate() {
  const created = await create()
  if (!created) return
  emit('toast', '活动已发起')
  drawerOpen.value = false
  window.location.hash = `#/created/${created.id}`
}

async function showDetail(groupId: number) {
  if (props.selectedId !== groupId) {
    window.location.hash = `#/created/${groupId}`
    return
  }
  chatMessages.value = []
  mobilePanel.value = 'discussion'
  await openDetail(groupId)
  view.value = 'detail'
}

function beginEditDemand() {
  if (!demand.value) return
  demandForm.value = JSON.parse(JSON.stringify(demand.value)) as GroupDemandInput
  demandTimeSlotsText.value = JSON.stringify(demand.value.availableTimeSlots, null, 2)
  demandAreasText.value = demand.value.activityAreas.join(', ')
  demandParticipantsText.value = demand.value.participantIds.join(', ')
}

async function saveDemand() {
  if (!detail.value || !demandForm.value) return
  try {
    demandForm.value.availableTimeSlots = JSON.parse(demandTimeSlotsText.value)
    demandForm.value.activityAreas = demandAreasText.value.split(',').map((value) => value.trim()).filter(Boolean)
    demandForm.value.participantIds = demandParticipantsText.value.split(',').map((value) => Number(value.trim())).filter((value) => Number.isInteger(value) && value > 0)
  } catch {
    emit('toast', '可用时间段必须是有效 JSON')
    return
  }
  if (await updateDemand(detail.value.id, demandForm.value)) {
    demandForm.value = null
    emit('toast', '公共需求已更新')
  }
}

function beginEditPlan() {
  if (!detail.value) return
  targetCity.value = detail.value.targetCity || ''
  travelDate.value = detail.value.travelDate || ''
  planEditing.value = true
}

async function savePlan() {
  if (!detail.value) return
  if (await updatePlan(detail.value.id)) {
    planEditing.value = false
    emit('toast', '计划已更新')
  }
}

function backToList() {
  window.location.hash = '#/created'
}

function onDeliberationStarted(result: { deliberationId: number; sessionId: number }) {
  activeDeliberation.value = result
  emit('toast', '已进入共享协商会话')
}

watch(() => props.selectedId, async (id) => {
  planEditing.value = false
  demandForm.value = null
  chatMessages.value = []
  mobilePanel.value = 'discussion'
  if (id === null || id === undefined) {
    closeDetail()
    view.value = 'list'
    return
  }
  view.value = 'detail'
  await openDetail(id)
}, { immediate: true })

onMounted(() => { void refreshGroups() })
</script>

<template>
  <section class="created-workspace" aria-label="发起活动工作区">
    <header class="created-page-head">
      <div>
        <h1>我发起的活动</h1>
        <p>和朋友一起，把下一段旅程慢慢定下来。</p>
      </div>
      <button class="created-button created-button--primary" type="button" @click="openDrawer">
        <span class="created-button__plus">＋</span>发起活动
      </button>
    </header>

    <section v-if="loading && !groups.length" class="created-state">
      <span class="loading-orbit" />正在整理你的旅程…
    </section>
    <section v-else-if="error && !groups.length" class="created-state created-state--error">
      <strong>{{ error }}</strong>
      <button class="created-button created-button--ghost" type="button" @click="refreshGroups">重新加载</button>
    </section>

    <ActivityDetailWorkspace v-else-if="view === 'detail' && detail" :detail="detail" :current-user-id="props.currentUserId" :can-manage="isOwner" @back="backToList" @edit="beginEditPlan" @toast="emit('toast', $event)">
      <template #discussion><GroupChatPanel :key="detail.id" :group-id="detail.id" :members="detail.members" :current-user-id="props.currentUserId" :status="detail.status" @messages="chatMessages = $event" /></template>
      <template #deliberation><DeliberationIntentWorkcard :key="detail.id" :group-id="detail.id" :messages="chatMessages" :readiness="readinessText(detail)" @started="onDeliberationStarted" /></template>
      <template #plan>
        <DayPlanWorkspace :group-id="detail.id" :is-owner="isOwner" />
        <form v-if="isOwner && planEditing" class="plan-editor" @submit.prevent="savePlan">
          <label>目的地 <input v-model="targetCity" placeholder="例如：厦门" maxlength="100"></label><label>出行日期 <input v-model="travelDate" type="date"></label>
          <button type="submit">保存城市与日期</button><button type="button" @click="planEditing = false">取消</button>
        </form>
      </template>
      <template #demand>
        <section class="demand-panel" aria-label="公共需求"><div class="demand-panel__head"><h3>公共需求</h3><button v-if="isOwner && demand && !demandForm" type="button" @click="beginEditDemand">编辑</button></div><div v-if="demandLoading">正在加载公共需求…</div><div v-else-if="demandError" role="alert">{{ demandError }} <button type="button" @click="showDetail(detail.id)">重试</button></div><div v-else-if="!demand">待商定</div><form v-else-if="demandForm" class="demand-form" @submit.prevent="saveDemand"><label>出发地<input v-model="demandForm.origin.name" required></label><label>经度<input v-model.number="demandForm.origin.longitude" type="number" step="any" min="-180" max="180" required></label><label>纬度<input v-model.number="demandForm.origin.latitude" type="number" step="any" min="-90" max="90" required></label><label>出行方式<select v-model="demandForm.travelMode"><option value="WALKING">步行</option><option value="BUS">公交</option><option value="SUBWAY">地铁</option><option value="TAXI">打车</option><option value="DRIVING">自驾</option></select></label><label>计划时长（分钟）<input v-model.number="demandForm.plannedDurationMin" type="number" min="1" required></label><label>最低预算<input v-model.number="demandForm.budgetMin" type="number" min="0"></label><label>最高预算<input v-model.number="demandForm.budgetMax" type="number" min="0"></label><label>活动区域（逗号分隔）<input v-model="demandAreasText"></label><label>参与成员 ID（逗号分隔）<input v-model="demandParticipantsText"></label><label class="demand-form__wide">可用时间段（JSON 数组）<textarea v-model="demandTimeSlotsText" rows="4" required></textarea></label><div><button type="submit" :disabled="demandSaving">{{ demandSaving ? '保存中…' : '保存' }}</button><button type="button" @click="demandForm = null">取消</button></div></form><dl v-else class="demand-summary"><div><dt>出发地</dt><dd>{{ demand.origin.name }}（{{ demand.origin.longitude }}, {{ demand.origin.latitude }}）</dd></div><div><dt>出行方式</dt><dd>{{ demand.travelMode }}</dd></div><div><dt>计划时长</dt><dd>{{ demand.plannedDurationMin }} 分钟</dd></div><div><dt>活动区域</dt><dd>{{ demand.activityAreas.join('、') || '未指定' }}</dd></div><div><dt>预算</dt><dd>{{ demand.budgetMin ?? '不限' }} – {{ demand.budgetMax ?? '不限' }}</dd></div><div><dt>参与成员</dt><dd>{{ demand.participantIds.join('、') || '全部成员' }}</dd></div></dl></section>
      </template>
    </ActivityDetailWorkspace>
    <!-- Replaced by the shared ActivityDetailWorkspace above. -->
    <!--
    <section v-else-if="view === 'detail' && !detail" class="created-detail">
      <section v-if="detailLoading && !detail" class="created-state"><span class="loading-orbit" />正在打开活动详情…</section>
      <section v-else-if="detailError && !detail" class="created-state created-state--error"><strong>{{ detailError }}</strong><button class="created-button created-button--ghost" type="button" @click="backToList">返回我的活动</button></section>
      <template v-else-if="detail">
        <p v-if="detailError" class="created-inline-error" role="alert">{{ detailError }} <button type="button" @click="showDetail(detail.id)">重试</button></p>
        <DetailSummaryHeader :detail="detail" :is-owner="isOwner" @back="backToList" @invite="inviteOpen = true" @edit="beginEditPlan" />
        <div class="created-detail__mobile-tabs" role="tablist" aria-label="活动详情面板">
          <button type="button" role="tab" :aria-selected="mobilePanel === 'discussion'" :class="{ 'is-on': mobilePanel === 'discussion' }" @click="mobilePanel = 'discussion'">讨论</button>
          <button type="button" role="tab" :aria-selected="mobilePanel === 'deliberation'" :class="{ 'is-on': mobilePanel === 'deliberation' }" @click="mobilePanel = 'deliberation'">协商</button>
        </div>
        <div class="created-detail__columns" :class="`is-mobile-${mobilePanel}`">
          <GroupChatPanel :key="detail.id" class="created-detail__discussion" :group-id="detail.id" :members="detail.members" :current-user-id="props.currentUserId" :status="detail.status" @messages="chatMessages = $event" />
           <div class="created-detail__work">
              <PreferenceWorkspace :group-id="detail.id" :members="detail.members" :status="detail.status" :current-user-id="props.currentUserId" />
              <DeliberationIntentWorkcard :key="detail.id" class="created-detail__deliberation" :group-id="detail.id" :messages="chatMessages" :readiness="readinessText(detail)" @started="onDeliberationStarted" />
             <DayPlanWorkspace :group-id="detail.id" :is-owner="isOwner" />
            <form v-if="isOwner && planEditing" class="plan-editor" @submit.prevent="savePlan">
              <label>目的地 <input v-model="targetCity" placeholder="例如：厦门" maxlength="100"></label>
              <label>出行日期 <input v-model="travelDate" type="date"></label>
              <button type="submit">保存城市与日期</button>
              <button type="button" @click="planEditing = false">取消</button>
            </form>
         <section class="demand-panel" aria-label="公共需求"><div class="demand-panel__head"><h3>公共需求</h3><button v-if="isOwner && demand && !demandForm" type="button" @click="beginEditDemand">编辑</button></div><div v-if="demandLoading">正在加载公共需求…</div><div v-else-if="demandError" role="alert">{{ demandError }} <button type="button" @click="showDetail(detail.id)">重试</button></div><div v-else-if="!demand">待商定</div><form v-else-if="demandForm" class="demand-form" @submit.prevent="saveDemand"><label>出发地<input v-model="demandForm.origin.name" required></label><label>经度<input v-model.number="demandForm.origin.longitude" type="number" step="any" min="-180" max="180" required></label><label>纬度<input v-model.number="demandForm.origin.latitude" type="number" step="any" min="-90" max="90" required></label><label>出行方式<select v-model="demandForm.travelMode"><option value="WALKING">步行</option><option value="BUS">公交</option><option value="SUBWAY">地铁</option><option value="TAXI">打车</option><option value="DRIVING">自驾</option></select></label><label>计划时长（分钟）<input v-model.number="demandForm.plannedDurationMin" type="number" min="1" required></label><label>最低预算<input v-model.number="demandForm.budgetMin" type="number" min="0"></label><label>最高预算<input v-model.number="demandForm.budgetMax" type="number" min="0"></label><label>活动区域（逗号分隔）<input v-model="demandAreasText"></label><label>参与成员 ID（逗号分隔）<input v-model="demandParticipantsText"></label><label class="demand-form__wide">可用时间段（JSON 数组）<textarea v-model="demandTimeSlotsText" rows="4" required></textarea></label><div><button type="submit" :disabled="demandSaving">{{ demandSaving ? '保存中…' : '保存' }}</button><button type="button" @click="demandForm = null">取消</button></div></form><dl v-else class="demand-summary"><div><dt>出发地</dt><dd>{{ demand.origin.name }}（{{ demand.origin.longitude }}, {{ demand.origin.latitude }}）</dd></div><div><dt>出行方式</dt><dd>{{ demand.travelMode }}</dd></div><div><dt>计划时长</dt><dd>{{ demand.plannedDurationMin }} 分钟</dd></div><div><dt>活动区域</dt><dd>{{ demand.activityAreas.join('、') || '待商定' }}</dd></div><div><dt>可用时间段</dt><dd>{{ demand.availableTimeSlots.length }} 个时间段</dd></div><div><dt>参与成员</dt><dd>{{ demand.participantIds.length }} 人</dd></div><div><dt>预算</dt><dd>{{ demand.budgetMin ?? '不限' }} - {{ demand.budgetMax ?? '不限' }}</dd></div></dl></section>
         <div class="created-members"><h3>同行者</h3><div v-for="member in detail.members" :key="member.userId" class="created-member"><span class="created-member__avatar">{{ (member.nickname || member.username || '?')[0] }}</span><div><strong>{{ member.nickname || member.username }}</strong><span>@{{ member.username }}</span></div><b>{{ displayRole(member.role) }}</b></div></div>
          </div>
        </div>
        <FriendInviteDrawer :group-id="detail.id" :members="detail.members" :open="inviteOpen" @close="inviteOpen = false" @toast="(message) => emit('toast', message)" />
      </template>
    </section>
    -->

    <section v-else class="created-list">
      <div class="created-toolbar">
        <div class="created-filters" role="group" aria-label="活动筛选">
          <button v-for="item in STAGE_FILTERS" :key="item.key" type="button" :class="{ 'is-on': filter === item.key }" @click="filter = item.key">{{ item.label }}</button>
        </div>
        <div class="created-sorts" role="group" aria-label="活动排序">
          <span>排序</span>
          <button type="button" :class="{ 'is-on': sort === 'recent' }" @click="sort = 'recent'">最近更新</button>
          <button type="button" :class="{ 'is-on': sort === 'created' }" @click="sort = 'created'">创建时间</button>
        </div>
      </div>

      <div v-if="!groups.length" class="created-empty created-empty--route">
        <div class="created-route-art" aria-hidden="true">
          <svg viewBox="0 0 420 260" role="presentation">
            <path class="created-route-art__path" d="M28 210 C90 205 75 145 132 152 S200 213 242 150 S315 59 389 74" />
            <path class="created-route-art__path created-route-art__path--accent" d="M28 210 C90 205 75 145 132 152 S200 213 242 150 S315 59 389 74" />
            <circle class="created-route-art__pin" cx="28" cy="210" r="8" />
            <circle class="created-route-art__dot" cx="389" cy="74" r="7" />
            <circle cx="132" cy="152" r="5" fill="var(--created-orange)" />
            <circle cx="242" cy="150" r="5" fill="var(--created-green)" />
          </svg>
          <span class="created-route-art__stamp">从这里<br>开始</span>
          <span class="created-route-art__label">一个名字，也是一段旅程的起点</span>
        </div>
        <div class="created-copy">
          <div class="created-eyebrow">A LITTLE TRIP, TOGETHER</div>
          <h2>你还没有发起过活动</h2>
          <p>先起个名字吧。时间、地点和想做的事，都可以之后和朋友一起商量。</p>
          <button class="created-button created-button--primary" type="button" @click="openDrawer"><span class="created-button__plus">＋</span>发起活动</button>
          <div class="created-foot"><i />创建后可以邀请朋友一起完善行程</div>
        </div>
      </div>

      <section v-else-if="!visibleGroups.length" class="created-state created-state--muted">
        没有符合当前筛选的活动。
      </section>

      <div v-else class="created-grid">
        <button v-for="group in visibleGroups" :key="group.id" type="button" class="act-card" @click="showDetail(group.id)">
          <header class="act-card__head">
            <h3 class="act-card__name">{{ group.name }}</h3>
            <span class="act-card__stage" :class="`act-card__stage--${stageOf(group)}`">{{ stageLabel(group) }}</span>
          </header>
          <dl class="act-card__facts">
            <div class="act-card__fact"><dt>城市</dt><dd>{{ displayCity(group.targetCity) }}</dd></div>
            <div class="act-card__fact"><dt>日期</dt><dd>{{ displayDate(group.travelDate) }}</dd></div>
            <div class="act-card__fact"><dt>同行者</dt><dd>{{ group.memberCount }} 人</dd></div>
          </dl>
          <footer class="act-card__foot">
            <template v-if="stageOf(group) === 'draft'">
              <span class="act-card__hint">还没有计划安排</span>
              <span class="act-card__cta">继续完善 →</span>
            </template>
            <template v-else-if="stageOf(group) === 'coBuilding'">
              <div class="act-card__progress" role="progressbar" :aria-valuenow="progressOf(group)" :aria-valuemin="1" :aria-valuemax="STAGE_TOTAL" :aria-label="`准备度 ${progressOf(group)} / ${STAGE_TOTAL}`">
                <i v-for="n in STAGE_TOTAL" :key="n" :class="{ on: n <= progressOf(group) }" />
              </div>
              <span class="act-card__hint">{{ readinessText(group) }}</span>
            </template>
            <template v-else>
              <span class="act-card__summary">{{ planSummary(group) }}</span>
              <span class="act-card__cta">查看计划 →</span>
            </template>
          </footer>
        </button>
      </div>
    </section>

    <Teleport to="body">
      <Transition name="drawer">
        <div v-if="drawerOpen" class="act-drawer-scrim" @click.self="closeDrawer">
          <aside class="act-drawer" role="dialog" aria-modal="true" aria-label="发起活动">
            <header class="act-drawer__head">
              <h2>发起活动</h2>
              <button type="button" class="act-drawer__close" aria-label="关闭" @click="closeDrawer">×</button>
            </header>
            <p class="act-drawer__sub">先给旅程一个名字，城市和日期之后还能和朋友一起商量。</p>
            <form class="act-drawer__form" @submit.prevent="onCreate">
              <label class="act-drawer__field">
                <span>活动名称 <b>必填</b></span>
                <input v-model="name" name="name" maxlength="100" placeholder="例如：周末去海边走走" autocomplete="off" required>
                <small>最多 100 个字</small>
              </label>
              <label class="act-drawer__field">
                <span>城市 <em>可选</em></span>
                <input v-model="targetCity" maxlength="100" placeholder="例如：厦门">
              </label>
              <label class="act-drawer__field">
                <span>出行日期 <em>可选</em></span>
                <input v-model="travelDate" type="date">
              </label>
              <div class="act-drawer__error" role="alert" aria-live="polite">{{ createError }}</div>
              <div class="act-drawer__actions">
                <button class="created-button created-button--primary" type="submit" :disabled="!canSubmit">{{ submitting ? '创建中…' : '创建活动' }}</button>
                <button class="created-button created-button--tertiary" type="button" @click="closeDrawer">取消</button>
              </div>
            </form>
          </aside>
        </div>
      </Transition>
    </Teleport>
  </section>
</template>

<style scoped>
.created-workspace { --created-paper: oklch(98.4% .018 78); --created-ink: oklch(28% .025 95); --created-muted: oklch(56% .025 83); --created-line: oklch(89% .025 80); --created-orange: oklch(64% .16 42); --created-orange-dark: oklch(51% .14 42); --created-orange-soft: oklch(93% .045 55); --created-green: oklch(54% .075 145); --created-green-soft: oklch(92% .05 105); --created-blue-soft: oklch(92% .035 235); color: var(--created-ink); min-height: calc(100vh - 110px); padding-bottom: 64px; }
.created-page-head { display:flex; align-items:flex-end; justify-content:space-between; gap:24px; padding-bottom:24px; border-bottom:1px solid var(--created-line); }
.created-page-head h1 { margin:0 0 8px; font-family: Georgia, 'Noto Serif SC', serif; font-size:clamp(27px, 3vw, 36px); font-weight:600; letter-spacing:-.035em; }
.created-page-head p, .created-detail > p { margin:0; color:var(--created-muted); font-size:13px; line-height:1.8; }
.created-button { display:inline-flex; align-items:center; justify-content:center; gap:7px; min-height:40px; border:1px solid transparent; border-radius:6px; padding:0 16px; font:600 12px/1 'Noto Sans SC', sans-serif; cursor:pointer; transition:transform .18s ease, background .18s ease, border-color .18s ease; }
.created-button:hover:not(:disabled) { transform:translateY(-1px); }
.created-button:disabled { opacity:.5; cursor:not-allowed; transform:none; }
.created-button--primary { background:var(--created-orange); color:oklch(99% .01 78); }
.created-button--primary:hover:not(:disabled) { background:var(--created-orange-dark); }
.created-button--ghost, .created-button--tertiary { background:transparent; border-color:var(--created-line); color:var(--created-muted); }
.created-button__plus { font-size:16px; line-height:0; }
.created-eyebrow { margin-bottom:14px; color:var(--created-orange-dark); font-size:10px; font-weight:700; letter-spacing:.11em; }
.created-empty--route { display:grid; grid-template-columns:minmax(220px,.8fr) minmax(310px,1fr); align-items:center; gap:clamp(30px,7vw,100px); min-height:430px; padding:55px 4% 36px; }
.created-route-art { position:relative; width:100%; max-width:440px; height:260px; justify-self:center; }
.created-route-art svg { width:100%; height:100%; overflow:visible; }
.created-route-art__path { fill:none; stroke:oklch(76% .035 78); stroke-width:2; stroke-dasharray:5 8; }
.created-route-art__path--accent { stroke:var(--created-orange); stroke-width:3; stroke-linecap:round; stroke-dasharray:2 8; }
.created-route-art__pin { fill:var(--created-paper); stroke:var(--created-orange); stroke-width:3; }
.created-route-art__dot { fill:var(--created-green); }
.created-route-art__stamp { position:absolute; right:2%; top:7%; padding:9px 11px; border:1px solid var(--created-line); border-radius:50%; transform:rotate(8deg); color:var(--created-green); background:oklch(99% .01 78); font-size:10px; line-height:1.2; text-align:center; }
.created-route-art__label { position:absolute; left:9%; bottom:11%; padding:4px 8px; color:var(--created-muted); background:var(--created-paper); font-size:11px; }
.created-copy { max-width:400px; }
.created-copy h2 { margin:0 0 12px; font-family:Georgia, 'Noto Serif SC', serif; font-size:28px; font-weight:600; line-height:1.35; letter-spacing:-.025em; }
.created-copy p { max-width:340px; margin:0; color:var(--created-muted); font-size:13px; line-height:1.85; }
.created-copy .created-button { margin-top:23px; }
.created-foot { display:flex; align-items:center; gap:8px; margin-top:28px; color:var(--created-muted); font-size:10px; }
.created-foot i { width:6px; height:6px; border-radius:50%; background:oklch(62% .07 120); }
.created-back { display:inline-flex; align-items:center; gap:8px; margin-bottom:24px; border:0; background:transparent; color:var(--created-muted); font-size:12px; font-weight:500; cursor:pointer; }
.created-state { display:grid; place-items:center; gap:12px; min-height:300px; color:var(--created-muted); font-size:13px; }
.created-state--error { color:oklch(49% .12 28); }
.created-state--muted { min-height:180px; }

.created-list { margin-top:28px; }
.created-toolbar { display:flex; align-items:center; justify-content:space-between; gap:16px; flex-wrap:wrap; margin-bottom:18px; }
.created-filters { display:flex; gap:4px; }
.created-filters button { border:1px solid transparent; border-radius:5px; padding:7px 12px; background:transparent; color:var(--created-muted); font-size:12px; cursor:pointer; transition:color .15s ease, background .15s ease; }
.created-filters button:hover { color:var(--created-ink); }
.created-filters button.is-on { background:var(--created-orange-soft); color:var(--created-orange-dark); font-weight:650; }
.created-sorts { display:flex; align-items:center; gap:4px; color:var(--created-muted); font-size:11px; }
.created-sorts > span { margin-right:4px; }
.created-sorts button { border:0; border-bottom:1px solid transparent; padding:4px 6px; background:transparent; color:var(--created-muted); font-size:11px; cursor:pointer; }
.created-sorts button.is-on { border-color:var(--created-orange); color:var(--created-ink); font-weight:650; }

.created-grid { display:grid; grid-template-columns:repeat(3, minmax(0,1fr)); gap:16px; }
.act-card { display:flex; flex-direction:column; gap:14px; min-height:178px; border:1px solid var(--created-line); border-radius:8px; padding:16px; background:oklch(99.5% .01 78); text-align:left; cursor:pointer; transition:transform .18s ease, box-shadow .18s ease, border-color .18s ease; }
.act-card:hover { transform:translateY(-2px); border-color:oklch(84% .05 55); box-shadow:0 12px 24px oklch(34% .03 78 / .1); }
.act-card__head { display:flex; align-items:flex-start; justify-content:space-between; gap:12px; }
.act-card__name { margin:0; font-family:Georgia, 'Noto Serif SC', serif; font-size:17px; font-weight:600; line-height:1.35; letter-spacing:-.01em; }
.act-card__stage { flex:none; padding:4px 8px; border-radius:4px; font-size:10px; font-weight:650; }
.act-card__stage--draft { background:oklch(95% .02 80); color:oklch(48% .02 60); }
.act-card__stage--coBuilding { background:var(--created-blue-soft); color:oklch(45% .07 235); }
.act-card__stage--planFormed { background:var(--created-green-soft); color:oklch(45% .06 145); }
.act-card__facts { display:grid; grid-template-columns:repeat(3, minmax(0,1fr)); gap:8px; margin:0; }
.act-card__fact { min-width:0; }
.act-card__fact dt { color:var(--created-muted); font-size:10px; }
.act-card__fact dd { margin:4px 0 0; font-size:12px; font-weight:550; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; }
.act-card__foot { display:flex; flex-direction:column; gap:8px; margin-top:auto; }
.act-card__hint { color:var(--created-muted); font-size:11px; }
.act-card__summary { color:var(--created-muted); font-size:11px; }
.act-card__cta { color:var(--created-orange-dark); font-size:11px; font-weight:650; }
.act-card__progress { display:flex; gap:5px; }
.act-card__progress i { flex:1; height:4px; border-radius:2px; background:oklch(91% .01 78); }
.act-card__progress i.on { background:var(--created-green); }

.act-drawer-scrim { position:fixed; inset:0; z-index:40; background:oklch(20% .02 60 / .42); }
.act-drawer { position:absolute; top:0; right:0; bottom:0; width:min(420px, 92vw); display:flex; flex-direction:column; padding:28px 26px 26px; background:var(--created-paper); box-shadow:-18px 0 40px oklch(20% .03 60 / .18); overflow-y:auto; }
.act-drawer__head { display:flex; align-items:center; justify-content:space-between; gap:12px; }
.act-drawer__head h2 { margin:0; font-family:Georgia, 'Noto Serif SC', serif; font-size:24px; font-weight:600; letter-spacing:-.02em; }
.act-drawer__close { display:grid; place-items:center; width:34px; height:34px; border:1px solid var(--created-line); border-radius:6px; background:transparent; color:var(--created-muted); font-size:20px; line-height:1; cursor:pointer; }
.act-drawer__sub { margin:10px 0 22px; color:var(--created-muted); font-size:12px; line-height:1.8; }
.act-drawer__form { display:flex; flex-direction:column; gap:16px; }
.act-drawer__field { display:flex; flex-direction:column; gap:7px; font-size:12px; font-weight:650; }
.act-drawer__field b { color:var(--created-orange-dark); }
.act-drawer__field em { color:var(--created-muted); font-style:normal; font-weight:400; }
.act-drawer__field input { height:44px; padding:0 12px; border:1px solid oklch(84% .025 78); border-radius:6px; outline:none; background:oklch(99% .01 78); color:var(--created-ink); font-size:13px; }
.act-drawer__field input:focus { border-color:var(--created-orange); box-shadow:0 0 0 3px oklch(64% .16 42 / .12); }
.act-drawer__field input::placeholder { color:oklch(67% .02 78); }
.act-drawer__field small { color:var(--created-muted); font-size:10px; font-weight:400; }
.act-drawer__error { min-height:17px; color:oklch(52% .16 28); font-size:11px; }
.act-drawer__actions { display:flex; align-items:center; gap:8px; margin-top:4px; }
.act-drawer__actions .created-button { flex:1; }

.drawer-enter-active, .drawer-leave-active { transition:opacity .22s ease; }
.drawer-enter-active .act-drawer, .drawer-leave-active .act-drawer { transition:transform .26s ease; }
.drawer-enter-from, .drawer-leave-to { opacity:0; }
.drawer-enter-from .act-drawer, .drawer-leave-to .act-drawer { transform:translateX(100%); }

.created-detail { margin-top:28px; }
.created-detail__mobile-tabs { display:none; }
.created-detail__columns { display:grid; grid-template-columns:minmax(0,1.1fr) minmax(0,.9fr); gap:24px; align-items:start; margin-top:20px; }
.created-inline-error { margin:12px 0 0; color:oklch(49% .12 28); font-size:11px; }
.created-inline-error button { margin-left:8px; border:1px solid var(--created-line); border-radius:4px; padding:4px 8px; background:transparent; cursor:pointer; }
@media (min-width:1200px) { .created-detail__columns { grid-template-columns:minmax(0,1.22fr) minmax(0,1fr); } }
@media (min-width:681px) and (max-width:1199px) { .created-detail__columns { grid-template-columns:repeat(2,minmax(0,1fr)); } }
@media (max-width:680px) {
  .created-detail__mobile-tabs { display:grid; grid-template-columns:repeat(2,1fr); gap:6px; margin-top:16px; }
  .created-detail__mobile-tabs button { min-height:38px; border:1px solid var(--created-line); border-radius:6px; background:transparent; color:var(--created-muted); font-size:12px; }
  .created-detail__mobile-tabs button.is-on { border-color:var(--created-orange); background:var(--created-orange-soft); color:var(--created-orange-dark); font-weight:650; }
  .created-detail__columns { display:block; margin-top:12px; }
  .created-detail__columns.is-mobile-discussion .created-detail__work { display:none; }
  .created-detail__columns.is-mobile-deliberation .created-detail__discussion { display:none; }
  .created-detail__columns.is-mobile-discussion .created-detail__discussion,
  .created-detail__columns.is-mobile-deliberation .created-detail__work { display:block; }
}
.created-detail__work { display:flex; flex-direction:column; gap:24px; }
.demand-panel { margin-top:28px; border-top:1px solid var(--created-line); padding-top:18px; }
.demand-panel__head { display:flex; align-items:center; justify-content:space-between; }
.demand-panel h3 { margin:0 0 12px; font-size:14px; }
.demand-panel button { border:1px solid var(--created-line); border-radius:4px; padding:5px 10px; background:transparent; cursor:pointer; }
.demand-summary { display:grid; grid-template-columns:repeat(4,1fr); gap:12px; margin:0; }
.demand-summary dt { color:var(--created-muted); font-size:10px; } .demand-summary dd { margin:5px 0 0; font-size:12px; }
.demand-form { display:grid; grid-template-columns:repeat(2, minmax(0,1fr)); gap:10px; } .demand-form label { display:grid; gap:5px; font-size:10px; color:var(--created-muted); } .demand-form input,.demand-form select { min-height:32px; border:1px solid var(--created-line); border-radius:4px; padding:0 8px; } .demand-form > div { display:flex; gap:8px; align-items:end; }
.plan-editor { display:flex; flex-wrap:wrap; gap:10px; align-items:end; margin-top:18px; padding:14px; border:1px solid var(--created-line); background:oklch(99% .01 78); }
.plan-editor label { display:grid; gap:5px; color:var(--created-muted); font-size:10px; }
.plan-editor input { min-height:34px; padding:0 9px; border:1px solid var(--created-line); border-radius:4px; }
.plan-editor button { min-height:34px; border:1px solid var(--created-line); border-radius:4px; padding:0 10px; background:transparent; font-size:11px; cursor:pointer; }
.created-detail__heading { display:flex; align-items:flex-start; justify-content:space-between; gap:20px; }
.created-detail__heading h2 { font-size:29px; }
.created-status { padding:6px 9px; border-radius:4px; background:var(--created-green-soft); color:oklch(45% .06 145); font-size:10px; white-space:nowrap; }
.created-detail__facts { display:grid; grid-template-columns:repeat(3,1fr); gap:12px; margin-top:28px; border-top:1px solid var(--created-line); border-bottom:1px solid var(--created-line); padding:18px 0; }
.created-detail__facts span, .created-detail__facts strong { display:block; }
.created-detail__facts span { color:var(--created-muted); font-size:10px; }
.created-detail__facts strong { margin-top:6px; font-size:14px; }
.created-detail__steps { display:grid; grid-template-columns:repeat(3,1fr); gap:12px; margin-top:28px; }
.created-detail__steps > div { border-top:2px solid oklch(83% .025 78); padding:15px 0; }
.created-detail__steps b { font-size:11px; }
.created-detail__steps span { display:block; margin-top:5px; color:var(--created-muted); font-size:10px; }
.created-members { margin-top:28px; border-top:1px solid var(--created-line); padding-top:22px; }
.created-members h3 { margin:0 0 12px; font-size:14px; }
.created-member { display:flex; align-items:center; gap:11px; padding:10px 0; }
.created-member__avatar { display:grid; place-items:center; width:32px; height:32px; border-radius:50%; background:var(--created-ink); color:oklch(99% .01 78); font-size:12px; font-weight:800; }
.created-member div { display:grid; gap:2px; flex:1; }
.created-member strong { font-size:12px; }
.created-member span { color:var(--created-muted); font-size:10px; }
.created-member b { color:var(--created-green); font-size:10px; }

@media (max-width:900px) { .created-grid { grid-template-columns:repeat(2, minmax(0,1fr)); } }
@media (max-width:850px) { .created-empty--route { grid-template-columns:.85fr 1fr; gap:22px; padding-left:0; padding-right:0; } .created-route-art { height:210px; } }
@media (max-width:620px) { .created-page-head { align-items:flex-start; padding-bottom:17px; } .created-page-head h1 { font-size:22px; } .created-page-head p { font-size:11px; } .created-empty--route { display:flex; flex-direction:column; align-items:stretch; gap:0; min-height:0; padding:28px 3px 24px; } .created-route-art { height:175px; align-self:center; } .created-route-art__stamp { right:9%; } .created-copy { max-width:none; } .created-copy h2 { font-size:24px; } .created-copy .created-button { margin-top:18px; } .created-foot { margin-top:20px; } .created-grid { grid-template-columns:1fr; } .created-toolbar { align-items:flex-start; flex-direction:column; gap:10px; } .created-detail__facts, .created-detail__steps { grid-template-columns:1fr; gap:3px; } .created-detail__steps > div { padding:10px 0; } }
@media (prefers-reduced-motion: reduce) { .created-button, .act-card { transition:none; } }
</style>
