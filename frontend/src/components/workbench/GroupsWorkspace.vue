<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { displayCity, displayDate, displayRole, useGroups } from '../../composables/useGroups'
import { useDiscussion } from '../../composables/useDiscussion'
import { useDeliberation } from '../../composables/useDeliberation'
import type { GroupDemandInput } from '../../types/group'

type Variant = 'A' | 'B' | 'C'
type View = 'empty' | 'form' | 'list' | 'detail'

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

const variant = ref<Variant>('A')
const { messages, loading: discussionLoading, sending: discussionSending, error: discussionError, draft, load: loadDiscussion, send: sendDiscussion } = useDiscussion()
const deliberation = ref<ReturnType<typeof useDeliberation> | null>(null)
const intentTopic = ref('')
const view = ref<View>('empty')
const returnView = ref<View>('empty')
const variantNames: Record<Variant, string> = {
  A: '路线起点',
  B: '活动目录',
  C: '旅行手记',
}
const hasGroups = computed(() => groups.value.length > 0)
const pageTitle = computed(() => detail.value?.name || '我发起的活动')
const isOwner = computed(() => Boolean(detail.value && groups.value.find((group) => group.id === detail.value?.id)?.role === 'OWNER'))
const demandForm = ref<GroupDemandInput | null>(null)
const demandTimeSlotsText = ref('')
const demandAreasText = ref('')
const demandParticipantsText = ref('')

async function refreshGroups() {
  await load()
  if (!detail.value) view.value = hasGroups.value ? 'list' : 'empty'
}

function startCreate() {
  returnView.value = view.value === 'list' ? 'list' : 'empty'
  name.value = ''
  view.value = 'form'
}

function backFromForm() {
  view.value = returnView.value
}

async function onCreate() {
  const created = await create()
  if (!created) return
  emit('toast', '活动已发起')
  await openDetail(created.id)
  await loadDiscussion(created.id)
  view.value = 'detail'
}

async function showDetail(groupId: number) {
  await openDetail(groupId)
  deliberation.value = useDeliberation(groupId)
  view.value = 'detail'
  await loadDiscussion(groupId)
}

async function startAiIntent() {
  if (!detail.value || !deliberation.value) return
  await deliberation.value.startIntent(messages.value.map((message) => message.content))
  intentTopic.value = deliberation.value.intent?.options[0] || ''
}

async function confirmAiIntent() {
  if (!deliberation.value || !intentTopic.value.trim()) return
  await deliberation.value.confirmIntent(intentTopic.value.trim())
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
}

async function savePlan() {
  if (!detail.value) return
  if (await updatePlan(detail.value.id)) emit('toast', '计划已更新')
}

function backToList() {
  closeDetail()
  view.value = hasGroups.value ? 'list' : 'empty'
}

function cycleVariant(delta: number) {
  const variants: Variant[] = ['A', 'B', 'C']
  const index = variants.indexOf(variant.value)
  variant.value = variants[(index + delta + variants.length) % variants.length]
}

onMounted(() => { void refreshGroups() })
</script>

<template>
  <section class="created-workspace" aria-label="发起活动工作区">
    <header class="created-page-head">
      <div>
        <h1>{{ pageTitle }}</h1>
        <p>和朋友一起，把下一段旅程慢慢定下来。</p>
      </div>
      <button v-if="view === 'list'" class="created-button created-button--primary" type="button" @click="startCreate">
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

    <template v-else-if="view === 'empty'">
      <div v-if="variant === 'A'" class="created-empty created-empty--route">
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
          <button class="created-button created-button--primary" type="button" @click="startCreate"><span class="created-button__plus">＋</span>发起活动</button>
          <div class="created-foot"><i />创建后可以邀请朋友一起完善行程</div>
        </div>
      </div>

      <div v-else-if="variant === 'B'" class="created-empty created-empty--directory">
        <div class="created-empty__inner">
          <div class="created-empty__icon" aria-hidden="true">↗</div>
          <h2>你还没有发起过活动</h2>
          <p>建一个活动，邀请朋友来一起完善计划。现在只需填写活动名称。</p>
          <button class="created-button created-button--primary" type="button" @click="startCreate"><span class="created-button__plus">＋</span>发起活动</button>
        </div>
      </div>

      <div v-else class="created-empty created-empty--journal">
        <div class="created-copy created-copy--journal">
          <div class="created-eyebrow">THE NEXT PAGE IS YOURS</div>
          <h2>你还没有发起过活动</h2>
          <p>每一趟旅行都可以从一个名字开始。把朋友叫上，接下来一起商量。</p>
          <button class="created-button created-button--primary" type="button" @click="startCreate"><span class="created-button__plus">＋</span>写下活动名字</button>
        </div>
        <div class="created-journal-art" aria-hidden="true">
          <svg viewBox="0 0 360 400" role="presentation">
            <path d="M-20 250 C75 230 117 185 186 206 S285 152 390 124" fill="none" stroke="oklch(99% .01 78)" stroke-width="2" stroke-dasharray="4 8" opacity=".8" />
            <path d="M-15 303 C76 285 106 240 180 256 S285 194 390 176" fill="none" stroke="oklch(69% .04 145)" stroke-width="1" opacity=".7" />
          </svg>
          <span class="created-journal-art__sun" />
          <span class="created-journal-art__hill created-journal-art__hill--back" />
          <span class="created-journal-art__hill" />
          <span class="created-journal-art__path" />
          <span class="created-journal-art__pin" />
          <div class="created-journal-art__paper"><small>未命名的旅程</small><strong>留一页给<br>下一次出发</strong><span>和朋友一起慢慢写完 →</span></div>
        </div>
      </div>
    </template>

    <section v-else-if="view === 'form'" class="created-form-wrap">
      <button class="created-back" type="button" @click="backFromForm">← 返回我的活动</button>
      <h2>这次活动叫什么？</h2>
      <p>先给旅程一个名字，其他安排可以在创建后和朋友一起商量。</p>
      <form @submit.prevent="onCreate">
        <label class="created-field-label" for="createdActivityName">活动名称</label>
        <input id="createdActivityName" v-model="name" class="created-name-input" name="name" maxlength="100" placeholder="例如：周末去海边走走" autocomplete="off" required>
        <div class="created-form-hint">最多 100 个字</div>
        <div class="created-form-error" role="alert" aria-live="polite">{{ createError }}</div>
        <div class="created-form-actions">
          <button class="created-button created-button--primary" type="submit" :disabled="!canSubmit">{{ submitting ? '创建中…' : '创建活动' }}</button>
          <button class="created-button created-button--tertiary" type="button" @click="backFromForm">取消</button>
        </div>
      </form>
    </section>

    <section v-else-if="view === 'detail'" class="created-detail">
      <section v-if="detailLoading" class="created-state"><span class="loading-orbit" />正在打开活动详情…</section>
      <section v-else-if="detailError" class="created-state created-state--error"><strong>{{ detailError }}</strong><button class="created-button created-button--ghost" type="button" @click="backToList">返回我的活动</button></section>
      <template v-else-if="detail">
        <button class="created-back" type="button" @click="backToList">← 返回我的活动</button>
        <div class="created-detail__heading"><div><div class="created-eyebrow">YOUR NEXT JOURNEY</div><h2>{{ detail.name }}</h2></div><span class="created-status">{{ detail.status === 'DISSOLVED' ? '已解散' : '共建中' }}</span></div>
        <p>活动已创建。邀请朋友加入后，可以一起讨论并补充城市、日期和需求。</p>
        <form class="plan-editor" @submit.prevent="savePlan">
          <label>目的地 <input v-model="targetCity" placeholder="例如：厦门" maxlength="100"></label>
          <label>出行日期 <input v-model="travelDate" type="date"></label>
          <button type="button" @click="beginEditPlan">读取当前计划</button>
          <button type="submit">保存城市与日期</button>
        </form>
         <div class="created-detail__facts"><div><span>活动地点</span><strong>{{ displayCity(detail.targetCity) }}</strong></div><div><span>出行日期</span><strong>{{ displayDate(detail.travelDate) }}</strong></div><div><span>同行者</span><strong>{{ detail.members.length }} 人</strong></div></div>
         <section class="demand-panel" aria-label="公共需求"><div class="demand-panel__head"><h3>公共需求</h3><button v-if="isOwner && demand && !demandForm" type="button" @click="beginEditDemand">编辑</button></div><div v-if="demandLoading">正在加载公共需求…</div><div v-else-if="demandError" role="alert">{{ demandError }} <button type="button" @click="showDetail(detail.id)">重试</button></div><div v-else-if="!demand">待商定</div><form v-else-if="demandForm" class="demand-form" @submit.prevent="saveDemand"><label>出发地<input v-model="demandForm.origin.name" required></label><label>经度<input v-model.number="demandForm.origin.longitude" type="number" step="any" min="-180" max="180" required></label><label>纬度<input v-model.number="demandForm.origin.latitude" type="number" step="any" min="-90" max="90" required></label><label>出行方式<select v-model="demandForm.travelMode"><option value="WALKING">步行</option><option value="BUS">公交</option><option value="SUBWAY">地铁</option><option value="TAXI">打车</option><option value="DRIVING">自驾</option></select></label><label>计划时长（分钟）<input v-model.number="demandForm.plannedDurationMin" type="number" min="1" required></label><label>最低预算<input v-model.number="demandForm.budgetMin" type="number" min="0"></label><label>最高预算<input v-model.number="demandForm.budgetMax" type="number" min="0"></label><label>活动区域（逗号分隔）<input v-model="demandAreasText"></label><label>参与成员 ID（逗号分隔）<input v-model="demandParticipantsText"></label><label class="demand-form__wide">可用时间段（JSON 数组）<textarea v-model="demandTimeSlotsText" rows="4" required></textarea></label><div><button type="submit" :disabled="demandSaving">{{ demandSaving ? '保存中…' : '保存' }}</button><button type="button" @click="demandForm = null">取消</button></div></form><dl v-else class="demand-summary"><div><dt>出发地</dt><dd>{{ demand.origin.name }}（{{ demand.origin.longitude }}, {{ demand.origin.latitude }}）</dd></div><div><dt>出行方式</dt><dd>{{ demand.travelMode }}</dd></div><div><dt>计划时长</dt><dd>{{ demand.plannedDurationMin }} 分钟</dd></div><div><dt>活动区域</dt><dd>{{ demand.activityAreas.join('、') || '待商定' }}</dd></div><div><dt>可用时间段</dt><dd>{{ demand.availableTimeSlots.length }} 个时间段</dd></div><div><dt>参与成员</dt><dd>{{ demand.participantIds.length }} 人</dd></div><div><dt>预算</dt><dd>{{ demand.budgetMin ?? '不限' }} - {{ demand.budgetMax ?? '不限' }}</dd></div></dl></section>
        <div class="created-detail__steps"><div><b>01 · 邀请朋友</b><span>把同行者加进活动</span></div><div><b>02 · 一起商量</b><span>讨论时间、地点和偏好</span></div><div><b>03 · 形成计划</b><span>整理成大家认可的行程</span></div></div>
        <section class="discussion-panel" aria-label="活动讨论区"><h3>活动讨论</h3><div v-if="discussionLoading">正在加载消息…</div><div v-else-if="discussionError" role="alert">{{ discussionError }} <button type="button" @click="detail && loadDiscussion(detail.id)">重试</button></div><div v-else-if="!messages.length">还没有消息，来说点什么吧。</div><ul v-else><li v-for="message in messages" :key="message.id"><span>{{ message.content }}</span></li></ul><form @submit.prevent="detail && sendDiscussion(detail.id)"><input v-model="draft" :disabled="discussionSending" maxlength="2000" placeholder="说点什么…"><button type="submit" :disabled="discussionSending || !draft.trim()">{{ discussionSending ? '发送中…' : '发送' }}</button></form></section>
         <section class="discussion-panel" aria-label="AI 协商意图"><h3>AI 协商</h3><button v-if="!deliberation?.intent" type="button" @click="startAiIntent">从群聊整理议题</button><div v-else><p>{{ deliberation.intent.summary }}</p><input v-model="intentTopic" maxlength="200" aria-label="确认议题"><button type="button" @click="confirmAiIntent">确认并进入共享会话</button></div><p v-if="deliberation?.error" role="alert">{{ deliberation.error }} <button type="button" @click="startAiIntent">重试</button></p></section>
         <div class="created-members"><h3>同行者</h3><div v-for="member in detail.members" :key="member.userId" class="created-member"><span class="created-member__avatar">{{ (member.nickname || member.username || '?')[0] }}</span><div><strong>{{ member.nickname || member.username }}</strong><span>@{{ member.username }}</span></div><b>{{ displayRole(member.role) }}</b></div></div>
      </template>
    </section>

    <section v-else class="created-list">
      <div v-if="variant === 'A'" class="created-route-list">
        <div class="created-route-list__heading"><span>旅程时间线</span><span>按最近更新</span></div>
        <button v-for="group in groups" :key="group.id" class="created-route-list__item" type="button" @click="showDetail(group.id)"><i /><div><strong>{{ group.name }}</strong><span>{{ group.memberCount }} 位同行者 · {{ displayDate(group.travelDate) }}</span></div><b>共建中　→</b></button>
      </div>
      <div v-else-if="variant === 'B'">
        <div class="created-modebar" role="group" aria-label="列表排序"><button class="is-on" type="button">最近创建</button><button type="button">按活动时间</button></div>
        <div class="created-list-table"><div class="created-list-row created-list-row--header"><span>活动</span><span>状态</span><span class="created-list-date">计划时间</span><span /></div><button v-for="group in groups" :key="group.id" class="created-list-row" type="button" @click="showDetail(group.id)"><div class="created-list-title"><span class="created-list-symbol">↗</span><div><strong>{{ group.name }}</strong><span>{{ group.memberCount }} 位同行者 · 最近更新</span></div></div><div><span class="created-list-status">共建中</span></div><div class="created-list-meta created-list-date">{{ displayDate(group.travelDate) }}</div><span class="created-row-arrow">→</span></button></div>
      </div>
      <div v-else class="created-journal-list"><button v-for="(group, index) in groups" :key="group.id" class="created-journal-list__item" type="button" @click="showDetail(group.id)"><span class="created-journal-list__date">{{ String(index + 1).padStart(2, '0') }} / {{ String(groups.length).padStart(2, '0') }}</span><div><small>和 {{ group.memberCount }} 位朋友 · {{ displayDate(group.travelDate) }}</small><h2>{{ group.name }}</h2><span class="created-list-status">共建中</span></div><b>↗</b></button></div>
    </section>

    <div class="created-bottom-switch" aria-label="工作区视觉方向">
      <button type="button" aria-label="上一个方向" @click="cycleVariant(-1)">‹</button>
      <span>{{ variant }} · {{ variantNames[variant] }}</span>
      <button type="button" aria-label="下一个方向" @click="cycleVariant(1)">›</button>
    </div>
  </section>
</template>

<style scoped>
.created-workspace { --created-paper: oklch(98.4% .018 78); --created-ink: oklch(28% .025 95); --created-muted: oklch(56% .025 83); --created-line: oklch(89% .025 80); --created-orange: oklch(64% .16 42); --created-orange-dark: oklch(51% .14 42); --created-orange-soft: oklch(93% .045 55); --created-green: oklch(54% .075 145); --created-green-soft: oklch(92% .05 105); --created-blue-soft: oklch(92% .035 235); color: var(--created-ink); min-height: calc(100vh - 110px); padding-bottom: 64px; }
.created-page-head { display:flex; align-items:flex-end; justify-content:space-between; gap:24px; padding-bottom:24px; border-bottom:1px solid var(--created-line); }
.created-page-head h1 { margin:0 0 8px; font-family: Georgia, 'Noto Serif SC', serif; font-size:clamp(27px, 3vw, 36px); font-weight:600; letter-spacing:-.035em; }
.created-page-head p, .created-form-wrap > p, .created-detail > p { margin:0; color:var(--created-muted); font-size:13px; line-height:1.8; }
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
.created-copy h2, .created-form-wrap h2, .created-detail h2 { margin:0 0 12px; font-family:Georgia, 'Noto Serif SC', serif; font-size:28px; font-weight:600; line-height:1.35; letter-spacing:-.025em; }
.created-copy p { max-width:340px; margin:0; color:var(--created-muted); font-size:13px; line-height:1.85; }
.created-copy .created-button { margin-top:23px; }
.created-foot { display:flex; align-items:center; gap:8px; margin-top:28px; color:var(--created-muted); font-size:10px; }
.created-foot i { width:6px; height:6px; border-radius:50%; background:oklch(62% .07 120); }
.created-empty--directory { display:flex; align-items:center; justify-content:center; min-height:360px; margin-top:18px; border-top:1px solid var(--created-line); text-align:center; }
.created-empty__inner { max-width:370px; padding:38px 18px; }
.created-empty__icon { display:grid; place-items:center; width:52px; height:52px; margin:0 auto 18px; border:1px solid oklch(84% .025 78); border-radius:50%; color:var(--created-green); font-size:22px; }
.created-empty__inner h2 { margin:0 0 8px; font-family:Georgia, 'Noto Serif SC', serif; font-size:20px; }
.created-empty__inner p { margin:0 auto 20px; color:var(--created-muted); font-size:12px; line-height:1.7; }
.created-empty--journal { display:grid; grid-template-columns:1fr .95fr; min-height:430px; margin-top:27px; overflow:hidden; background:oklch(92% .02 90); border-radius:3px; }
.created-copy--journal { display:flex; flex-direction:column; justify-content:center; align-items:flex-start; max-width:none; padding:clamp(30px,5vw,66px); background:oklch(99% .01 78); }
.created-copy--journal h2 { font-size:27px; }
.created-journal-art { position:relative; min-height:390px; overflow:hidden; background:oklch(90% .045 150); }
.created-journal-art svg { position:absolute; inset:0; width:100%; height:100%; }
.created-journal-art__sun { position:absolute; top:19%; right:21%; width:70px; height:70px; border-radius:50%; background:oklch(80% .1 78); }
.created-journal-art__hill { position:absolute; bottom:-10%; left:-8%; width:120%; height:54%; border-radius:50% 50% 0 0; background:oklch(60% .07 145); transform:rotate(-5deg); }
.created-journal-art__hill--back { bottom:6%; left:27%; width:90%; height:38%; background:oklch(72% .05 145); transform:rotate(7deg); }
.created-journal-art__path { position:absolute; left:42%; bottom:15%; width:95px; height:145px; border-left:2px dashed oklch(99% .01 78 / .8); border-radius:50%; transform:rotate(26deg); }
.created-journal-art__pin { position:absolute; left:46%; bottom:38%; width:14px; height:14px; border:3px solid oklch(99% .01 78); border-radius:50%; background:var(--created-orange); }
.created-journal-art__paper { position:absolute; right:12%; bottom:12%; width:175px; padding:14px 15px 16px; background:oklch(97% .02 84); box-shadow:7px 8px 0 oklch(30% .03 145 / .12); transform:rotate(4deg); }
.created-journal-art__paper small { color:var(--created-orange-dark); font-size:9px; letter-spacing:.12em; }
.created-journal-art__paper strong { display:block; margin-top:7px; font:600 16px/1.35 Georgia, 'Noto Serif SC', serif; }
.created-journal-art__paper span { display:block; margin-top:6px; color:var(--created-muted); font-size:9px; }
.created-form-wrap { max-width:680px; margin:48px auto 0; }
.created-back { display:inline-flex; align-items:center; gap:8px; margin-bottom:24px; border:0; background:transparent; color:var(--created-muted); font-size:12px; font-weight:500; cursor:pointer; }
.created-form-wrap h2 { font-size:25px; }
.created-form-wrap form { margin-top:27px; }
.created-field-label { display:block; margin-bottom:8px; font-size:12px; font-weight:650; }
.created-name-input { width:100%; height:50px; padding:0 14px; border:1px solid oklch(84% .025 78); border-radius:6px; outline:none; background:oklch(99% .01 78); color:var(--created-ink); font-size:14px; }
.created-name-input:focus { border-color:var(--created-orange); box-shadow:0 0 0 3px oklch(64% .16 42 / .12); }
.created-name-input::placeholder { color:oklch(67% .02 78); }
.created-form-hint { margin-top:8px; color:var(--created-muted); font-size:10px; }
.created-form-error { min-height:17px; margin-top:8px; color:oklch(52% .16 28); font-size:11px; }
.created-form-actions { display:flex; align-items:center; gap:8px; margin-top:22px; }
.created-state { display:grid; place-items:center; gap:12px; min-height:300px; color:var(--created-muted); font-size:13px; }
.created-state--error { color:oklch(49% .12 28); }
.created-list { margin-top:28px; }
.created-route-list { margin:31px 0 0 5%; max-width:820px; }
.created-route-list__heading { display:flex; justify-content:space-between; padding:0 0 12px 29px; color:var(--created-muted); font-size:10px; }
.created-route-list__heading span:first-child { color:var(--created-ink); font-size:12px; font-weight:650; }
.created-route-list__item { position:relative; display:grid; grid-template-columns:26px minmax(0,1fr) auto; align-items:center; gap:17px; width:100%; min-height:78px; border:0; border-left:1px solid oklch(84% .025 78); padding:12px 0; background:transparent; text-align:left; cursor:pointer; }
.created-route-list__item > i { position:relative; left:-6px; width:11px; height:11px; border:2px solid var(--created-orange); border-radius:50%; background:var(--created-paper); }
.created-route-list__item > div { margin-left:-11px; }
.created-route-list__item strong { font-size:13px; }
.created-route-list__item span { display:block; margin-top:5px; color:var(--created-muted); font-size:10px; }
.created-route-list__item b { color:var(--created-green); font-size:10px; font-weight:600; }
.created-route-list__item:hover strong { color:var(--created-orange-dark); }
.created-modebar { display:flex; gap:0; margin-bottom:18px; border-bottom:1px solid var(--created-line); }
.created-modebar button { border:0; border-bottom:2px solid transparent; padding:10px 14px; background:transparent; color:var(--created-muted); font-size:11px; cursor:pointer; }
.created-modebar button.is-on { border-color:var(--created-orange); color:var(--created-ink); font-weight:700; }
.created-list-table { margin-top:10px; }
.created-list-row { display:grid; grid-template-columns:minmax(210px,1.6fr) minmax(110px,.7fr) minmax(130px,.8fr) auto; align-items:center; gap:18px; width:100%; border:0; border-bottom:1px solid var(--created-line); padding:17px 12px; background:transparent; color:var(--created-ink); text-align:left; }
.created-list-row:not(.created-list-row--header) { cursor:pointer; }
.created-list-row:not(.created-list-row--header):hover { background:oklch(99% .01 78 / .7); }
.created-list-row--header { padding-top:9px; padding-bottom:9px; color:var(--created-muted); font-size:10px; }
.created-list-title { display:flex; align-items:center; gap:13px; }
.created-list-symbol { display:grid; place-items:center; width:39px; height:39px; border-radius:8px; background:var(--created-green-soft); color:var(--created-green); font-size:17px; }
.created-list-title strong { display:block; font-size:13px; }
.created-list-title span, .created-list-meta { display:block; margin-top:4px; color:var(--created-muted); font-size:10px; }
.created-list-status { display:inline-block; width:max-content; padding:5px 8px; border-radius:4px; background:var(--created-green-soft); color:oklch(45% .06 145); font-size:10px; }
.created-row-arrow { color:var(--created-muted); font-size:16px; }
.created-journal-list { margin-top:23px; border-top:1px solid var(--created-line); }
.created-journal-list__item { display:grid; grid-template-columns:100px minmax(0,1fr) auto; align-items:center; gap:22px; width:100%; border:0; border-bottom:1px solid var(--created-line); padding:22px 10px; background:transparent; text-align:left; cursor:pointer; }
.created-journal-list__date { align-self:start; padding-top:4px; color:oklch(59% .02 78); font:11px Georgia, serif; }
.created-journal-list__item small { color:var(--created-muted); font-size:10px; }
.created-journal-list__item h2 { margin:5px 0 9px; font:600 19px/1.25 Georgia, 'Noto Serif SC', serif; }
.created-journal-list__item > b { color:var(--created-orange); font-size:19px; }
.created-journal-list__item:hover h2 { color:var(--created-orange-dark); }
.created-detail { margin-top:28px; }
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
.created-bottom-switch { position:fixed; right:30px; bottom:18px; z-index:3; display:flex; align-items:center; gap:7px; padding:6px 8px; border:1px solid var(--created-line); border-radius:5px; background:oklch(99% .01 78 / .93); box-shadow:0 10px 25px oklch(34% .03 78 / .08); }
.created-bottom-switch button { display:grid; place-items:center; width:28px; height:28px; border:0; border-radius:4px; background:transparent; color:var(--created-muted); font-size:18px; cursor:pointer; }
.created-bottom-switch button:hover { background:var(--created-orange-soft); color:var(--created-orange-dark); }
.created-bottom-switch span { min-width:100px; color:var(--created-muted); font-size:10px; text-align:center; }
@media (max-width:850px) { .created-empty--route { grid-template-columns:.85fr 1fr; gap:22px; padding-left:0; padding-right:0; } .created-route-art { height:210px; } .created-empty--journal { grid-template-columns:1fr .85fr; } .created-journal-art__paper { right:7%; } .created-list-row { grid-template-columns:minmax(180px,1.2fr) minmax(85px,.6fr) auto; } .created-list-row .created-list-date { display:none; } }
@media (max-width:620px) { .created-page-head { align-items:flex-start; padding-bottom:17px; } .created-page-head h1 { font-size:22px; } .created-page-head p { font-size:11px; } .created-empty--route { display:flex; flex-direction:column; align-items:stretch; gap:0; min-height:0; padding:28px 3px 24px; } .created-route-art { height:175px; align-self:center; } .created-route-art__stamp { right:9%; } .created-copy { max-width:none; } .created-copy h2, .created-copy--journal h2 { font-size:24px; } .created-copy .created-button { margin-top:18px; } .created-foot { margin-top:20px; } .created-empty--directory { min-height:300px; } .created-empty--journal { grid-template-columns:1fr; min-height:0; } .created-copy--journal { min-height:320px; padding:50px 25px 28px; } .created-journal-art { min-height:245px; } .created-journal-art__paper { width:145px; right:9%; bottom:9%; } .created-journal-art__sun { width:48px; height:48px; } .created-route-list { margin-left:10px; } .created-route-list__item { grid-template-columns:22px minmax(0,1fr); gap:12px; } .created-route-list__item > b { grid-column:2; margin-left:-10px; margin-top:-2px; } .created-list-row { grid-template-columns:minmax(0,1fr) auto; gap:8px; padding:13px 4px; } .created-list-row--header span:nth-child(n+2), .created-list-meta { display:none; } .created-list-status { grid-column:1; } .created-row-arrow { grid-column:2; grid-row:1 / span 2; } .created-form-wrap { margin-top:28px; } .created-detail__facts, .created-detail__steps { grid-template-columns:1fr; gap:3px; } .created-detail__steps > div { padding:10px 0; } .created-bottom-switch { right:50%; transform:translateX(50%); bottom:10px; } }
@media (prefers-reduced-motion: reduce) { .created-button, .created-list-row, .created-route-list__item { transition:none; } }
</style>
