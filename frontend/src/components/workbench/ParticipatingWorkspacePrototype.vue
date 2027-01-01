<script setup lang="ts">
import { computed, onMounted, watch, nextTick, ref } from 'vue'
import { useParticipatingWorkspace } from '../../composables/useParticipatingWorkspace'
import type { ParticipatingGroupSummary } from '../../types/group'
import GroupChatPanel from './GroupChatPanel.vue'
import DeliberationIntentWorkcard from './DeliberationIntentWorkcard.vue'
import ActivityDetailWorkspace from './ActivityDetailWorkspace.vue'

const workspace = useParticipatingWorkspace()
const props = defineProps<{ selectedId: number | null; currentUserId: number | null }>()
const selectedGroup = computed(() => workspace.list.state.value.status === 'ready'
  ? workspace.list.state.value.data.find((group) => group.id === props.selectedId) ?? null : null)
const detail = computed(() => workspace.detail.state.value.status === 'ready' ? workspace.detail.state.value.data : null)
const groups = computed(() => workspace.list.state.value.status === 'ready' ? workspace.list.state.value.data : [])
const activeGroups = computed(() => groups.value.filter(({ status }) => status === 'ACTIVE'))
const historyGroups = computed(() => groups.value.filter(({ status }) => status === 'DISSOLVED'))
const deliberations = computed(() => workspace.deliberations.state.value.status === 'ready' ? workspace.deliberations.state.value.data : [])
const plan = computed(() => workspace.plan.state.value.status === 'ready' ? workspace.plan.state.value.data : null)
const demand = computed(() => workspace.demand.state.value.status === 'ready' ? workspace.demand.state.value.data : null)
const chatMessages = ref<string[]>([])
const readiness = computed(() => !detail.value?.targetCity || !detail.value.travelDate ? '城市或日期待商定' : '正在和成员一起商量')

function open(group: ParticipatingGroupSummary) { window.location.hash = `#/joined/${group.id}` }
function back() { window.location.hash = '#/joined' }
watch(() => props.selectedId, async (id) => {
  chatMessages.value = []
  void workspace.open(id)
  await nextTick()
  document.querySelector('.workbench-main')?.scrollTo({ top: 0 })
}, { immediate: true })
onMounted(() => { void workspace.loadList() })
</script>

<template>
  <div class="participating-prototype">
    <template v-if="props.selectedId === null">
      <header class="pp-head">
        <div><p class="pp-kicker">SHARED JOURNEYS</p><h1>参与的活动</h1><p class="pp-subtitle">和同行的人一起，把旅程慢慢定下来。</p></div>
        <div v-if="workspace.list.state.value.status === 'ready'" class="pp-count"><strong>{{ activeGroups.length }}</strong><span>项进行中</span></div>
      </header>
      <section v-if="workspace.list.state.value.status === 'idle' || workspace.list.state.value.status === 'loading'" class="pp-state-panel" role="status">正在读取参与活动…</section>
      <section v-else-if="workspace.list.state.value.status === 'error'" class="pp-state-panel pp-error" role="alert"><strong>活动列表暂时无法加载</strong><button type="button" class="pp-retry" @click="workspace.loadList">重新加载</button></section>
      <section v-else-if="!activeGroups.length && !historyGroups.length" class="pp-state-panel"><strong>还没有参与的同行活动</strong><p>好友邀请你加入活动并接受后，会出现在这里。</p></section>
      <template v-else>
        <section v-if="activeGroups.length" class="pp-list-section" aria-label="进行中的活动"><h2>进行中 <span>{{ activeGroups.length }}</span></h2><div class="pp-grid">
          <button v-for="item in activeGroups" :key="item.id" class="pp-card" type="button" @click="open(item)">
            <div class="pp-card-top"><span class="pp-state"><i />进行中</span><span class="pp-arrow" aria-hidden="true">↗</span></div><h2>{{ item.name }}</h2><div class="pp-place">{{ item.targetCity || '待商定' }} <span>·</span> {{ item.travelDate || '日期待商定' }}</div><footer><span>{{ item.memberCount }} 位同行</span><span class="pp-owner">发起人 {{ item.ownerName || '待确认' }}</span></footer>
          </button>
        </div></section>
        <section v-if="historyGroups.length" class="pp-list-section pp-history" aria-label="已解散活动历史"><h2>历史活动 <span>{{ historyGroups.length }}</span></h2><div class="pp-grid">
          <button v-for="item in historyGroups" :key="item.id" class="pp-card" type="button" @click="open(item)">
            <div class="pp-card-top"><span class="pp-state pp-state--closed"><i />已解散 · 只读</span><span class="pp-arrow" aria-hidden="true">↗</span></div><h2>{{ item.name }}</h2><div class="pp-place">{{ item.targetCity || '待商定' }} <span>·</span> {{ item.travelDate || '日期待商定' }}</div><footer><span>{{ item.memberCount }} 位同行</span><span class="pp-owner">发起人 {{ item.ownerName || '待确认' }}</span></footer>
          </button>
        </div></section>
      </template>
    </template>

    <section v-else class="pp-detail">
      <section v-if="!detail" class="pp-state-panel" :role="workspace.detail.state.value.status === 'error' ? 'alert' : 'status'">
        <strong>{{ workspace.detail.state.value.status === 'error' ? '活动详情暂时无法加载' : '正在打开活动详情…' }}</strong>
        <button v-if="workspace.detail.state.value.status === 'error'" type="button" class="pp-retry" @click="workspace.open(props.selectedId)">重新加载</button>
      </section>
      <ActivityDetailWorkspace v-else :detail="detail" :current-user-id="currentUserId" :owner-name="selectedGroup?.ownerName" @back="back">
        <template #discussion><h3>活动讨论</h3><GroupChatPanel :key="detail.id" :group-id="detail.id" :members="detail.members" :current-user-id="currentUserId" :status="detail.status" @messages="chatMessages = $event" /></template>
        <template #deliberation>
          <h3>活动协商</h3>
          <DeliberationIntentWorkcard v-if="detail.status === 'ACTIVE'" :key="`intent-${detail.id}`" :group-id="detail.id" :messages="chatMessages" :readiness="readiness" />
          <div v-else-if="workspace.deliberations.state.value.status === 'idle' || workspace.deliberations.state.value.status === 'loading'" class="pp-resource-state" role="status">正在读取协商…</div>
          <div v-else-if="workspace.deliberations.state.value.status === 'error'" class="pp-resource-state pp-error" role="alert">协商暂时不可用 <button class="pp-retry" @click="workspace.retryDeliberations(detail.id)">重试</button></div>
          <div v-else-if="!deliberations.length" class="pp-resource-state">还没有协商话题。</div>
          <div v-else class="pp-topic-list"><div v-for="topic in deliberations" :key="topic.id" class="pp-topic"><span class="pp-topic-icon">{{ topic.status === 'OPEN' ? '进行中' : '已结束' }}</span><div><strong>{{ topic.topic }}</strong><small>{{ topic.status }}</small></div></div></div>
        </template>
        <template #plan><h3>当天计划</h3><div v-if="workspace.plan.state.value.status === 'idle' || workspace.plan.state.value.status === 'loading'" class="pp-resource-state" role="status">正在读取计划…</div><div v-else-if="workspace.plan.state.value.status === 'error'" class="pp-resource-state pp-error" role="alert">计划暂时不可用 <button class="pp-retry" @click="workspace.retryPlan(detail.id)">重试</button></div><div v-else-if="!plan" class="pp-resource-state">当天计划尚未生成。</div><div v-else class="pp-resource-state"><strong>{{ plan.status === 'CONFIRMED' ? '已确认计划' : '计划待确认' }}</strong><pre>{{ JSON.stringify(plan.overview, null, 2) }}</pre><small>{{ plan.votesFor }} 人赞成 · {{ plan.votesAgainst }} 人反对</small></div></template>
        <template #demand><h3>公共需求</h3><div v-if="workspace.demand.state.value.status === 'idle' || workspace.demand.state.value.status === 'loading'" class="pp-resource-state" role="status">正在读取公共需求…</div><div v-else-if="workspace.demand.state.value.status === 'error'" class="pp-resource-state pp-error" role="alert">公共需求暂时不可用 <button class="pp-retry" @click="workspace.retryDemand(detail.id)">重试</button></div><div v-else-if="!demand" class="pp-resource-state">公共需求尚未填写。</div><div v-else class="pp-demand-list"><div class="pp-demand-row"><span>出发地</span><strong>{{ demand.origin.name }}</strong></div><div class="pp-demand-row"><span>活动区域</span><strong>{{ demand.activityAreas.join('、') || '待商定' }}</strong></div><div class="pp-demand-row"><span>出行方式</span><strong>{{ demand.travelMode }}</strong></div><div class="pp-demand-row"><span>预算范围</span><strong>{{ demand.budgetMin ?? '不限' }} – {{ demand.budgetMax ?? '不限' }}</strong></div><div class="pp-demand-row"><span>计划时长</span><strong>{{ demand.plannedDurationMin }} 分钟</strong></div></div></template>
      </ActivityDetailWorkspace>
    </section>
  </div>
</template>

<style>
.participating-prototype{--ink:#263b36;--muted:#74817b;--line:#e2e9e3;--green:#35765c;--paper:#f7f9f5;color:var(--ink);min-height:calc(100vh - 76px);padding:34px clamp(22px,4vw,60px) 72px;background:var(--paper);font-family:inherit}.pp-head,.pp-detail{max-width:1320px;margin:0 auto}.pp-head{display:flex;justify-content:space-between;align-items:end;margin-bottom:32px}.pp-kicker{margin:0 0 8px;font-size:10px;font-weight:750;letter-spacing:1.2px;color:#718177}.pp-head h1{font-size:32px;line-height:1.15;margin:0;font-weight:720;letter-spacing:0}.pp-subtitle{margin:10px 0 0;color:var(--muted);font-size:14px}.pp-count{display:flex;align-items:baseline;gap:8px;color:var(--muted)}.pp-count strong{font-size:25px;color:var(--ink)}.pp-count span{font-size:12px}.pp-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(270px,1fr));gap:14px}.pp-card{min-height:190px;text-align:left;border:1px solid var(--line);background:#fff;border-radius:7px;padding:18px 20px 15px;color:inherit;cursor:pointer;transition:transform .18s,border-color .18s}.pp-card:hover{transform:translateY(-2px);border-color:#abc8b5}.pp-card:focus-visible,.pp-retry:focus-visible{outline:3px solid #78a98a;outline-offset:3px}.pp-card-top{display:flex;justify-content:space-between;align-items:center}.pp-state{display:inline-flex;gap:7px;align-items:center;color:var(--green);font-size:11px;font-weight:650}.pp-state i{width:7px;height:7px;border-radius:50%;background:#62a87e}.pp-state--closed{color:#766c62}.pp-state--closed i{background:#a69b8e}.pp-arrow{color:#84958b;font-size:20px}.pp-card h2{margin:20px 0 6px;font-size:19px;line-height:1.3}.pp-place{font-size:13px;color:#65736c}.pp-card footer{display:flex;align-items:center;gap:9px;margin-top:22px;font-size:11px;color:#718078}.pp-list-section{margin:0 auto 34px}.pp-list-section>h2{display:flex;align-items:center;gap:9px;margin:0 0 13px;font-size:17px}.pp-list-section>h2 span{font-size:11px;color:#74817b;font-weight:600}.pp-history{padding-top:25px;border-top:1px solid #e2e9e3}.pp-state-panel{display:grid;place-items:center;align-content:center;gap:12px;min-height:230px;color:var(--muted);font-size:13px}.pp-state-panel p{margin:0}.pp-retry{border:1px solid #d8e2d9;border-radius:4px;background:#fff;color:var(--ink);padding:7px 11px;cursor:pointer}.pp-resource-state{color:var(--muted);font-size:12px;line-height:1.7}.pp-resource-state pre{max-height:180px;overflow:auto;white-space:pre-wrap;overflow-wrap:anywhere}.pp-resource-state small{display:block;margin-top:8px}.pp-error{color:#974e3b}.pp-topic-list,.pp-demand-list{display:grid;gap:10px}.pp-topic{display:flex;align-items:center;gap:12px;padding:10px;border:1px solid var(--line);border-radius:5px;background:#fff}.pp-topic-icon{font-size:10px;color:var(--green)}.pp-topic>div{display:grid;gap:3px;font-size:12px}.pp-topic small,.pp-demand-row span{color:var(--muted);font-size:10px}.pp-demand-row{display:flex;justify-content:space-between;gap:10px;padding:8px 0;border-bottom:1px solid var(--line);font-size:12px}.pp-demand-row strong{text-align:right}.pp-detail>section:first-child{margin-top:18px}
</style>
