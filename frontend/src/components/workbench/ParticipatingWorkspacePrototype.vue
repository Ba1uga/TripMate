<script setup lang="ts">
import { computed, onMounted, watch, nextTick } from 'vue'
import { formatMessageTime, messageSenderName, type MemberDisplay } from '../../domain/chatMessages'
import { useParticipatingWorkspace } from '../../composables/useParticipatingWorkspace'
import type { ParticipatingGroupSummary } from '../../types/group'

const workspace = useParticipatingWorkspace()
const { selectedId } = defineProps<{ selectedId: number | null }>()
const selectedGroup = computed(() => workspace.list.state.value.status === 'ready'
  ? workspace.list.state.value.data.find((group) => group.id === selectedId) ?? null : null)
const activeDetail = computed(() => workspace.detail.state.value.status === 'ready' ? workspace.detail.state.value.data : null)
const groupItems = computed(() => workspace.list.state.value.status === 'ready' ? workspace.list.state.value.data : [])
const activeItems = computed(() => groupItems.value.filter(({ status }) => status === 'ACTIVE'))
const historyItems = computed(() => groupItems.value.filter(({ status }) => status === 'DISSOLVED'))
const discussionPage = computed(() => workspace.discussion.state.value.status === 'ready' ? workspace.discussion.state.value.data : null)
const deliberationItems = computed(() => workspace.deliberations.state.value.status === 'ready' ? workspace.deliberations.state.value.data : [])
const planValue = computed(() => workspace.plan.state.value.status === 'ready' ? workspace.plan.state.value.data : null)
const demandValue = computed(() => workspace.demand.state.value.status === 'ready' ? workspace.demand.state.value.data : null)
const membersById = computed(() => new Map((activeDetail.value?.members ?? []).map((member) => [member.userId, member])))
function label(member: MemberDisplay | undefined) { return member?.nickname || member?.username || '成员' }
function open(group: ParticipatingGroupSummary) { window.location.hash = `#/joined/${group.id}` }
function back() { window.location.hash = '#/joined' }
function jump(id: string) { document.getElementById(id)?.scrollIntoView({ block: 'start' }) }
watch(() => selectedId, async (id) => {
  void workspace.open(id)
  await nextTick()
  document.querySelector('.workbench-main')?.scrollTo({ top: 0 })
}, { immediate: true })
onMounted(() => { void workspace.loadList() })
</script>

<template>
  <div class="participating-prototype">
    <template v-if="selectedId === null">
      <header class="pp-head">
        <div><p class="pp-kicker">SHARED JOURNEYS</p><h1>参与的活动</h1><p class="pp-subtitle">和同行的人一起，把旅程慢慢定下来。</p></div>
        <div v-if="workspace.list.state.value.status === 'ready'" class="pp-count"><strong>{{ activeItems.length }}</strong><span>项进行中</span></div>
      </header>
      <section v-if="workspace.list.state.value.status === 'loading' || workspace.list.state.value.status === 'idle'" class="pp-state-panel" role="status">正在读取参与活动…</section>
      <section v-else-if="workspace.list.state.value.status === 'error'" class="pp-state-panel pp-error" role="alert"><strong>活动列表暂时无法加载</strong><button type="button" class="pp-retry" @click="workspace.loadList">重新加载</button></section>
      <section v-else-if="!activeItems.length && !historyItems.length" class="pp-state-panel"><strong>还没有参与的同行活动</strong><p>好友邀请你加入活动并接受后，会出现在这里。</p></section>
      <template v-else>
       <section v-if="activeItems.length" class="pp-list-section" aria-label="进行中的活动"><h2>进行中 <span>{{ activeItems.length }}</span></h2><div class="pp-grid">
        <button v-for="item in activeItems" :key="item.id" class="pp-card" type="button" @click="open(item)">
          <div class="pp-card-top"><span class="pp-state"><i />进行中</span><span class="pp-arrow" aria-hidden="true">↗</span></div>
          <h2>{{ item.name }}</h2><div class="pp-place">{{ item.targetCity || '待商定' }} <span>·</span> {{ item.travelDate || '日期待商定' }}</div>
          <footer><span>{{ item.memberCount }} 位同行</span><span class="pp-owner">发起人 {{ item.ownerName || '待确认' }}</span></footer>
        </button>
       </div></section>
       <section v-if="historyItems.length" class="pp-list-section pp-history" aria-label="已解散活动历史"><h2>历史活动 <span>{{ historyItems.length }}</span></h2><div class="pp-grid">
        <button v-for="item in historyItems" :key="item.id" class="pp-card" type="button" @click="open(item)">
          <div class="pp-card-top"><span class="pp-state pp-state--closed"><i />已解散 · 只读</span><span class="pp-arrow" aria-hidden="true">↗</span></div>
          <h2>{{ item.name }}</h2><div class="pp-place">{{ item.targetCity || '待商定' }} <span>·</span> {{ item.travelDate || '日期待商定' }}</div>
          <footer><span>{{ item.memberCount }} 位同行</span><span class="pp-owner">发起人 {{ item.ownerName || '待确认' }}</span></footer>
        </button>
       </div></section>
      </template>
    </template>

    <section v-else class="pp-detail">
      <button class="pp-back" type="button" @click="back"><span aria-hidden="true">←</span> 返回参与活动</button>
      <section v-if="workspace.detail.state.value.status === 'loading' || workspace.detail.state.value.status === 'idle'" class="pp-state-panel" role="status">正在打开活动详情…</section>
      <section v-else-if="workspace.detail.state.value.status === 'error'" class="pp-state-panel pp-error" role="alert"><strong>活动详情暂时无法加载</strong><button type="button" class="pp-retry" @click="workspace.open(selectedId)">重新加载</button></section>
      <template v-else-if="activeDetail">
        <div v-if="activeDetail.status === 'DISSOLVED'" class="pp-readonly-banner" role="note"><strong>历史活动 · 只读</strong><span>活动已解散，以下内容仅供查看。</span></div>
        <header class="pp-detail-hero"><div><p class="pp-kicker">SHARED JOURNEY · {{ activeDetail.status === 'DISSOLVED' ? 'HISTORY' : 'ACTIVE' }}</p><div class="pp-detail-title"><h1>{{ activeDetail.name }}</h1><span class="pp-state" :class="{ 'pp-state--closed': activeDetail.status === 'DISSOLVED' }"><i />{{ activeDetail.status === 'DISSOLVED' ? '已解散' : '进行中' }}</span></div><p class="pp-detail-meta">{{ activeDetail.targetCity || '待商定' }} <span>·</span> {{ activeDetail.travelDate || '日期待商定' }}</p></div></header>
        <section class="pp-detail-overview"><div class="pp-overview-label">旅程概览</div><div class="pp-overview-stat"><small>活动发起人</small><strong>{{ selectedGroup?.ownerName || '待确认' }}</strong></div><div class="pp-overview-stat"><small>同行成员</small><strong>{{ activeDetail.members.length }} 位成员</strong><div class="pp-avatars"><i v-for="member in activeDetail.members.slice(0, 5)" :key="member.userId">{{ label(member).slice(0, 1) }}</i></div></div><div class="pp-overview-stat"><small>活动状态</small><strong>{{ activeDetail.status === 'DISSOLVED' ? '已解散 · 只读' : '进行中' }}</strong></div></section>
        <nav class="pp-detail-nav" aria-label="活动内容"><a href="#pp-discussion" @click.prevent="jump('pp-discussion')">讨论</a><a href="#pp-deliberation" @click.prevent="jump('pp-deliberation')">协商</a><a href="#pp-plan" @click.prevent="jump('pp-plan')">当天计划</a><a href="#pp-demand" @click.prevent="jump('pp-demand')">公共需求</a><a href="#pp-members" @click.prevent="jump('pp-members')">成员</a></nav>
        <section class="pp-detail-content">
          <div class="pp-main-column">
            <article id="pp-discussion" class="pp-module"><header><div><p class="pp-kicker">DISCUSSION</p><h2>活动讨论</h2></div></header>
              <div v-if="workspace.discussion.state.value.status === 'loading' || workspace.discussion.state.value.status === 'idle'" class="pp-resource-state" role="status">正在读取讨论…</div>
              <div v-else-if="workspace.discussion.state.value.status === 'error'" class="pp-resource-state pp-error" role="alert">讨论加载失败 <button class="pp-retry" type="button" @click="workspace.loadDiscussion(0, 50)">重试</button></div>
              <div v-else-if="!discussionPage?.items.length" class="pp-resource-state">还没有讨论消息。</div>
              <div v-else class="pp-messages"><div v-for="message in discussionPage.items" :key="message.id" class="pp-message"><span class="pp-message-avatar">{{ label(membersById.get(message.senderId)).slice(0, 1) }}</span><div><div class="pp-message-meta"><strong>{{ messageSenderName(message.senderId, membersById) }}</strong><time>{{ formatMessageTime(message.createdAt) }}</time></div><p>{{ message.content }}</p></div></div><button v-if="discussionPage.hasNext" class="pp-text-link" type="button" @click="workspace.loadDiscussion(discussionPage.page + 1, 50)">查看更多讨论 →</button></div>
            </article>
            <article id="pp-deliberation" class="pp-module"><header><div><p class="pp-kicker">DELIBERATION</p><h2>活动协商</h2></div></header>
              <div v-if="workspace.deliberations.state.value.status === 'loading' || workspace.deliberations.state.value.status === 'idle'" class="pp-resource-state" role="status">正在读取协商…</div><div v-else-if="workspace.deliberations.state.value.status === 'error'" class="pp-resource-state pp-error" role="alert">协商暂时不可用 <button class="pp-retry" type="button" @click="workspace.retryDeliberations(activeDetail.id)">重试</button></div><div v-else-if="!deliberationItems.length" class="pp-resource-state">还没有协商话题。</div><div v-else class="pp-topic-list"><div v-for="topic in deliberationItems" :key="topic.id" class="pp-topic"><span class="pp-topic-icon">{{ topic.status === 'OPEN' ? '进行中' : '已结束' }}</span><div><strong>{{ topic.topic }}</strong><small>{{ topic.status }}</small></div></div></div>
            </article>
          </div>
          <aside class="pp-side-column">
            <article id="pp-plan" class="pp-module"><header><div><p class="pp-kicker">DAY PLAN</p><h2>当天计划</h2></div></header><div v-if="workspace.plan.state.value.status === 'loading' || workspace.plan.state.value.status === 'idle'" class="pp-resource-state" role="status">正在读取计划…</div><div v-else-if="workspace.plan.state.value.status === 'error'" class="pp-resource-state pp-error" role="alert">计划暂时不可用 <button class="pp-retry" type="button" @click="workspace.retryPlan(activeDetail.id)">重试</button></div><div v-else-if="!planValue" class="pp-resource-state">当天计划尚未生成。</div><div v-else class="pp-resource-state"><strong>{{ planValue.status === 'CONFIRMED' ? '已确认计划' : '计划待确认' }}</strong><pre>{{ JSON.stringify(planValue.overview, null, 2) }}</pre><small>{{ planValue.votesFor }} 人赞成 · {{ planValue.votesAgainst }} 人反对</small></div></article>
            <article id="pp-demand" class="pp-module"><header><div><p class="pp-kicker">TRIP DETAILS</p><h2>公共需求</h2></div></header><div v-if="workspace.demand.state.value.status === 'loading' || workspace.demand.state.value.status === 'idle'" class="pp-resource-state" role="status">正在读取公共需求…</div><div v-else-if="workspace.demand.state.value.status === 'error'" class="pp-resource-state pp-error" role="alert">公共需求暂时不可用 <button class="pp-retry" type="button" @click="workspace.retryDemand(activeDetail.id)">重试</button></div><div v-else-if="!demandValue" class="pp-resource-state">公共需求尚未填写。</div><div v-else class="pp-demand-list"><div class="pp-demand-row"><span>出发地</span><strong>{{ demandValue.origin.name }}</strong></div><div class="pp-demand-row"><span>活动区域</span><strong>{{ demandValue.activityAreas.join('、') || '待商定' }}</strong></div><div class="pp-demand-row"><span>出行方式</span><strong>{{ demandValue.travelMode }}</strong></div><div class="pp-demand-row"><span>预算范围</span><strong>{{ demandValue.budgetMin ?? '不限' }} – {{ demandValue.budgetMax ?? '不限' }}</strong></div><div class="pp-demand-row"><span>计划时长</span><strong>{{ demandValue.plannedDurationMin }} 分钟</strong></div></div></article>
            <article id="pp-members" class="pp-module"><header><div><p class="pp-kicker">THE GROUP</p><h2>同行成员</h2></div></header><div class="pp-member-list"><div v-for="member in activeDetail.members" :key="member.userId" class="pp-member"><img v-if="member.avatarUrl" :src="member.avatarUrl" :alt="`${label(member)}头像`"><span v-else class="pp-message-avatar">{{ label(member).slice(0, 1) }}</span><div><strong>{{ label(member) }}</strong><small>{{ member.role === 'OWNER' ? '发起人' : '成员' }}</small></div></div></div></article>
          </aside>
        </section>
      </template>
      <section v-else class="pp-state-panel"><strong>活动不存在、已不可访问或不属于当前账号</strong><button class="pp-retry" type="button" @click="back">返回参与活动</button></section>
    </section>
  </div>
</template>

<style>
.participating-prototype{--ink:#263b36;--muted:#74817b;--line:#e2e9e3;--green:#35765c;--paper:#f7f9f5;color:var(--ink);min-height:calc(100vh - 76px);padding:34px clamp(22px,4vw,60px) 72px;background:var(--paper);font-family:inherit}.pp-head,.pp-detail{max-width:1320px;margin:0 auto}.pp-head{display:flex;justify-content:space-between;align-items:end;margin-bottom:32px}.pp-kicker{margin:0 0 8px;font-size:10px;font-weight:750;letter-spacing:1.2px;color:#718177}.pp-head h1,.pp-detail-title h1{font-size:32px;line-height:1.15;margin:0;font-weight:720;letter-spacing:0}.pp-subtitle{margin:10px 0 0;color:var(--muted);font-size:14px}.pp-count{display:flex;align-items:baseline;gap:8px;color:var(--muted)}.pp-count strong{font-size:25px;color:var(--ink)}.pp-count span{font-size:12px}.pp-grid{max-width:1320px;margin:auto;display:grid;grid-template-columns:repeat(auto-fit,minmax(270px,1fr));gap:14px}.pp-card{min-height:190px;text-align:left;border:1px solid var(--line);background:#fff;border-radius:7px;padding:18px 20px 15px;color:inherit;cursor:pointer;transition:transform .18s,border-color .18s}.pp-card:hover{transform:translateY(-2px);border-color:#abc8b5}.pp-card:focus-visible,.pp-back:focus-visible,.pp-retry:focus-visible{outline:3px solid #78a98a;outline-offset:3px}.pp-card-top{display:flex;justify-content:space-between;align-items:center}.pp-state{display:inline-flex;gap:7px;align-items:center;color:var(--green);font-size:11px;font-weight:650}.pp-state i{width:7px;height:7px;border-radius:50%;background:#62a87e}.pp-arrow{color:#84958b;font-size:20px}.pp-card h2{margin:20px 0 6px;font-size:19px;line-height:1.3}.pp-place{font-size:13px;color:#65736c}.pp-card footer{display:flex;align-items:center;gap:9px;margin-top:22px;font-size:11px;color:#718078}.pp-avatars{display:flex}.pp-avatars i,.pp-message-avatar{display:grid;place-items:center;width:27px;height:27px;border-radius:50%;background:#e8f0e8;color:#386a51;font-size:11px;font-style:normal;font-weight:650}.pp-avatars i+i{margin-left:-5px;border:2px solid white}.pp-owner{margin-left:auto;color:#596b60}.pp-state-panel{max-width:1320px;margin:36px auto;padding:30px 24px;border:1px solid var(--line);border-radius:7px;background:white;display:flex;align-items:center;gap:14px;flex-wrap:wrap;color:var(--ink)}.pp-state-panel p{width:100%;margin:0;color:var(--muted)}.pp-error{color:#8c4139}.pp-retry{border:1px solid #a9bdb0;border-radius:5px;padding:8px 12px;background:#fff;color:var(--green);font:inherit;cursor:pointer;min-height:40px}.pp-back{display:flex;align-items:center;gap:9px;border:0;background:transparent;color:var(--green);font:inherit;font-size:13px;padding:4px 0 20px;cursor:pointer}.pp-back span{font-size:22px}.pp-detail-hero{display:flex;justify-content:space-between;align-items:center;padding:8px 0 22px}.pp-detail-title{display:flex;align-items:center;gap:14px}.pp-detail-meta{margin:9px 0 0;color:var(--muted);font-size:14px}.pp-detail-overview{display:grid;grid-template-columns:150px repeat(3,minmax(0,1fr));gap:18px;padding:18px 0;border-top:1px solid var(--line);border-bottom:1px solid var(--line)}.pp-overview-label{font-size:12px;color:var(--muted)}.pp-overview-stat{display:grid;align-content:start;gap:6px}.pp-overview-stat small{font-size:11px;color:var(--muted)}.pp-overview-stat strong{font-size:14px}.pp-detail-nav{display:flex;gap:24px;overflow-x:auto;border-bottom:1px solid var(--line);margin:0 0 22px}.pp-detail-nav a{flex:none;padding:13px 0;color:#53675c;text-decoration:none;font-size:13px}.pp-detail-nav a:focus-visible{outline:2px solid #527c60;outline-offset:2px}.pp-detail-content{display:grid;grid-template-columns:minmax(0,1.25fr) minmax(280px,.75fr);gap:18px}.pp-main-column,.pp-side-column{display:grid;align-content:start;gap:16px}.pp-module{scroll-margin-top:18px;padding:18px 20px;border:1px solid var(--line);border-radius:7px;background:#fff}.pp-module header{display:flex;justify-content:space-between;align-items:center;margin-bottom:14px}.pp-module header h2{margin:0;font-size:18px}.pp-module header .pp-kicker{margin-bottom:5px}.pp-resource-state{color:#64736b;font-size:13px;line-height:1.6}.pp-resource-state pre{white-space:pre-wrap;overflow-wrap:anywhere;font:inherit;color:var(--ink)}.pp-resource-state small{color:var(--muted)}.pp-messages{display:grid;gap:16px}.pp-message{display:flex;gap:10px}.pp-message-meta{display:flex;align-items:baseline;gap:10px}.pp-message-meta strong,.pp-member strong{font-size:12px}.pp-message-meta time{font-size:10px;color:var(--muted)}.pp-message p{margin:4px 0 0;font-size:13px;line-height:1.55;color:#45594e}.pp-text-link{margin-top:8px;border:0;background:transparent;color:var(--green);font:inherit;font-size:12px;cursor:pointer}.pp-topic-list,.pp-demand-list,.pp-member-list{display:grid;gap:12px}.pp-topic,.pp-member{display:flex;align-items:center;gap:10px}.pp-topic-icon{min-width:58px;color:var(--green);font-size:11px}.pp-topic strong{font-size:13px}.pp-topic small,.pp-member small{display:block;margin-top:3px;color:var(--muted);font-size:11px}.pp-demand-row{display:flex;justify-content:space-between;gap:12px;border-bottom:1px solid #edf0eb;padding:9px 0;font-size:12px}.pp-demand-row span{color:var(--muted)}.pp-demand-row strong{text-align:right;font-weight:600}.pp-member img{width:28px;height:28px;border-radius:50%;object-fit:cover}.pp-member>div{min-width:0}@media(max-width:760px){.participating-prototype{min-height:100dvh;padding:24px 18px 48px}.pp-head{margin-bottom:24px}.pp-head h1,.pp-detail-title h1{font-size:25px}.pp-detail-title{align-items:flex-start;flex-direction:column;gap:7px}.pp-detail-overview{grid-template-columns:repeat(2,minmax(0,1fr));gap:14px}.pp-overview-label{grid-column:1/-1}.pp-detail-content{grid-template-columns:1fr}.pp-detail-nav{gap:18px}.pp-card footer{flex-wrap:wrap}.pp-owner{width:100%;margin-left:0}.workbench-view:has(.pp-detail)>.workbench-sidebar,.workbench-view:has(.pp-detail)>.workbench-main>.workbench-topbar{display:none}.workbench-view:has(.pp-detail)>.workbench-main{position:fixed;inset:0;z-index:8;height:100dvh;min-height:100dvh;padding:0;overflow:auto}.workbench-view:has(.pp-detail) .participating-prototype{padding-top:max(18px,env(safe-area-inset-top));padding-bottom:max(32px,env(safe-area-inset-bottom))}}
</style>

<style>
.pp-list-section{max-width:1320px;margin:0 auto 34px}.pp-list-section>h2{display:flex;align-items:center;gap:9px;margin:0 0 13px;font-size:17px}.pp-list-section>h2 span{font-size:11px;color:#74817b;font-weight:600}.pp-history{padding-top:25px;border-top:1px solid #e2e9e3}.pp-state--closed{color:#766c62}.pp-state--closed i{background:#a69b8e}.pp-readonly-banner{display:flex;align-items:center;gap:12px;margin:0 0 18px;padding:13px 16px;border-left:3px solid #8b8175;background:#f0efeb;color:#514e48;font-size:13px}.pp-readonly-banner span{color:#6e6a63}
@media(max-width:640px){.pp-readonly-banner{align-items:flex-start;flex-direction:column;gap:4px}.pp-card footer{align-items:flex-start;flex-direction:column}}
</style>
