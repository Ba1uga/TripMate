<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import {
  allPrerequisitesResolved,
  canConfirmDayPlan,
  DAY_TOPICS,
  DAY_TOPIC_LABELS,
  DAY_VOTE_LABELS,
  detectConflicts,
  deriveDayVoteStatus,
  publishBlockReason,
  voteProgress,
  type DayOverview,
  type DayTopicState,
  type DayTopicType,
  type DayVote,
} from '../../domain/dayPlan'

const props = withDefaults(defineProps<{
  groupId: number
  isOwner: boolean
  topics?: DayTopicState[]
  overview?: DayOverview | null
  vote?: DayVote
}>(), {
  topics: () => DAY_TOPICS.map(({ type }) => ({ type, status: 'OPEN' as const })),
  overview: null,
  vote: () => ({ votes: [], totalMembers: 1 }),
})

const emit = defineEmits<{ confirm: []; generate: []; retry: []; vote: [choice: 'FOR' | 'AGAINST'] }>()
const activeTopic = ref<DayTopicType>('PLACE')
// 每个话题独立保存草稿与候选选择，切换标签不会丢失状态。
const topicDrafts = reactive<Record<DayTopicType, string>>({ PLACE: '', DINING: '', ACTIVITY: '' })
const selectedOptions = reactive<Record<DayTopicType, string>>({ PLACE: '', DINING: '', ACTIVITY: '' })

const topicMap = computed(() => new Map(props.topics.map((topic) => [topic.type, topic])))
const activeTopicState = computed(() => topicMap.value.get(activeTopic.value) || { type: activeTopic.value, status: 'OPEN' as const })
const prerequisitesResolved = computed(() => allPrerequisitesResolved(props.topics))
const conflicts = computed(() => props.overview ? detectConflicts(props.overview) : [])
const voteStatus = computed(() => deriveDayVoteStatus(props.vote))
const voteLabel = computed(() => DAY_VOTE_LABELS[voteStatus.value])
const progress = computed(() => voteProgress(props.vote))
const blockReason = computed(() => publishBlockReason(voteStatus.value))
const canPublish = computed(() => props.isOwner && prerequisitesResolved.value && canConfirmDayPlan(voteStatus.value))

function chooseTopic(type: DayTopicType) {
  activeTopic.value = type
}

function confirmPlan() {
  if (!canPublish.value) return
  emit('confirm')
}
</script>

<template>
  <section class="day-plan-workspace" :data-group-id="groupId" aria-label="当天总计划工作区">
    <header class="day-plan-workspace__header">
      <div>
        <span class="day-plan-workspace__eyebrow">DAY PLAN</span>
        <h3>当天总计划</h3>
      </div>
      <span v-if="!prerequisitesResolved" class="day-plan-workspace__badge day-plan-workspace__badge--pending">等待前置话题</span>
      <span v-else class="day-plan-workspace__badge">三项话题已完成</span>
    </header>

    <nav class="day-plan-tabs" aria-label="计划话题">
      <button
        v-for="topic in DAY_TOPICS"
        :key="topic.type"
        type="button"
        :class="{ 'is-active': activeTopic === topic.type }"
        :aria-current="activeTopic === topic.type ? 'page' : undefined"
        @click="chooseTopic(topic.type)"
      >
        {{ topic.label }}
        <span v-if="topicMap.get(topic.type)?.status === 'RESOLVED'" aria-label="已完成">✓</span>
      </button>
    </nav>

    <section class="day-plan-topic-card" :aria-label="`${DAY_TOPIC_LABELS[activeTopic]}话题工作卡`">
      <div class="day-plan-topic-card__head">
        <div>
          <span class="day-plan-topic-card__label">{{ DAY_TOPIC_LABELS[activeTopic] }}工作卡</span>
          <strong>{{ activeTopicState.status === 'RESOLVED' ? '已确认版本' : activeTopicState.status === 'SKIPPED' ? '已跳过，待补充' : '正在协商' }}</strong>
        </div>
        <span v-if="activeTopicState.summary" class="day-plan-topic-card__summary">{{ activeTopicState.summary }}</span>
      </div>
      <label class="day-plan-topic-card__draft">
        <span>本话题备注</span>
        <textarea v-model="topicDrafts[activeTopic]" rows="2" :placeholder="`记录${DAY_TOPIC_LABELS[activeTopic]}候选或成员意见…`" />
      </label>
      <p class="day-plan-topic-card__hint">切换其他话题后，本卡片草稿与选择会保留。</p>
      <label class="day-plan-topic-card__draft">
        <span>当前候选</span>
        <input v-model="selectedOptions[activeTopic]" :placeholder="`选择${DAY_TOPIC_LABELS[activeTopic]}候选`" />
      </label>
    </section>

    <section v-if="!prerequisitesResolved" class="day-plan-gate" role="status">
      <strong>完成地点、餐饮和活动后生成当天总览</strong>
      <span>当前仍有未确认话题，请先完成前置协商。</span>
    </section>

    <template v-else>
      <section class="day-plan-overview" aria-label="当天总览">
        <div class="day-plan-section-heading"><h4>当天总览</h4><span>{{ overview?.items.length || 0 }} 项安排</span></div>
        <button v-if="!overview" type="button" class="day-plan-vote__confirm" @click="emit('generate')">生成当天总览</button>
        <ul v-if="overview?.items.length" class="day-plan-items">
          <li v-for="item in overview.items" :key="item.id">
            <strong>{{ item.title }}</strong>
            <span>{{ item.timeSlot ? `${item.timeSlot.startMin}–${item.timeSlot.endMin} 分钟` : '时间待定' }}</span>
            <span>{{ item.cost === null ? '预算待定' : `¥${item.cost}` }}</span>
          </li>
        </ul>
        <p v-else class="day-plan-empty">暂无当天安排，完成候选确认后会显示在这里。</p>
      </section>

      <section class="day-plan-conflicts" aria-label="计划冲突">
        <div class="day-plan-section-heading"><h4>冲突检查</h4><span>{{ conflicts.length ? `${conflicts.length} 项需要处理` : '未发现冲突' }}</span></div>
        <ul v-if="conflicts.length" class="day-plan-conflicts__list">
          <li v-for="conflict in conflicts" :key="`${conflict.kind}-${conflict.itemIds.join('-')}`"><b>{{ conflict.kind === 'TIME' ? '时间' : conflict.kind === 'BUDGET' ? '预算' : '路线' }}</b>{{ conflict.message }}</li>
        </ul>
        <p v-else class="day-plan-clear">时间、预算和路线均可行。</p>
      </section>

      <section v-if="overview" class="day-plan-vote" aria-label="全员投票">
        <div class="day-plan-section-heading"><h4>全员投票</h4><span class="day-plan-vote__status" :class="`is-${voteStatus.toLowerCase()}`">{{ voteLabel }}</span></div>
        <p>已投 {{ progress.voted }} / {{ progress.total }} 人</p>
        <div class="day-plan-vote__bar" role="progressbar" :aria-valuenow="progress.voted" :aria-valuemin="0" :aria-valuemax="progress.total"><i :style="{ width: `${progress.total ? Math.min(100, progress.voted / progress.total * 100) : 0}%` }" /></div>
        <div v-if="voteStatus !== 'CONFIRMED'" class="day-plan-vote__actions" aria-label="投票选择">
          <button type="button" @click="emit('vote', 'FOR')">赞成当天计划</button>
          <button type="button" @click="emit('vote', 'AGAINST')">需要重新讨论</button>
        </div>
        <p v-if="blockReason" class="day-plan-vote__notice">{{ blockReason }}</p>
        <button v-if="isOwner" type="button" class="day-plan-vote__confirm" :disabled="!canPublish" :title="blockReason || '发布当天计划'" @click="confirmPlan">确认并发布当天计划</button>
        <p v-if="voteStatus === 'CONFIRMED'" class="day-plan-vote__confirmed" role="status">当天计划已确认</p>
      </section>
    </template>
  </section>
</template>

<style scoped>
.day-plan-workspace { border:1px solid var(--created-line); border-radius:8px; padding:18px; background:oklch(99% .01 78); }
.day-plan-workspace__header,.day-plan-section-heading,.day-plan-topic-card__head { display:flex; align-items:flex-start; justify-content:space-between; gap:12px; }
.day-plan-workspace__eyebrow { color:var(--created-orange-dark); font-size:10px; font-weight:700; letter-spacing:.1em; }
.day-plan-workspace h3 { margin:4px 0 0; font:600 17px/1.35 Georgia, 'Noto Serif SC', serif; }
.day-plan-workspace__badge,.day-plan-vote__status { border-radius:999px; padding:4px 8px; background:var(--created-green-soft); color:var(--created-green); font-size:10px; font-weight:700; white-space:nowrap; }
.day-plan-workspace__badge--pending { background:var(--created-orange-soft); color:var(--created-orange-dark); }
.day-plan-tabs { display:flex; gap:6px; margin:16px 0 10px; border-bottom:1px solid var(--created-line); }
.day-plan-tabs button { border:0; border-bottom:2px solid transparent; padding:8px 10px; background:transparent; color:var(--created-muted); font-size:11px; cursor:pointer; }
.day-plan-tabs button.is-active { border-color:var(--created-orange); color:var(--created-ink); font-weight:700; }
.day-plan-topic-card,.day-plan-overview,.day-plan-conflicts,.day-plan-vote { margin-top:12px; border:1px solid var(--created-line); border-radius:6px; padding:13px; }
.day-plan-topic-card__label { display:block; color:var(--created-muted); font-size:10px; }
.day-plan-topic-card__head strong { display:block; margin-top:4px; font-size:13px; }
.day-plan-topic-card__summary { color:var(--created-muted); font-size:11px; }
.day-plan-topic-card__draft { display:grid; gap:5px; margin-top:12px; color:var(--created-muted); font-size:10px; }
.day-plan-topic-card textarea,.day-plan-topic-card input { width:100%; box-sizing:border-box; border:1px solid var(--created-line); border-radius:4px; padding:8px; background:white; color:inherit; font:inherit; resize:vertical; }
.day-plan-topic-card__hint,.day-plan-gate,.day-plan-empty,.day-plan-clear,.day-plan-vote p { color:var(--created-muted); font-size:11px; line-height:1.7; }
.day-plan-gate { display:grid; gap:4px; margin-top:12px; padding:13px; background:var(--created-orange-soft); }
.day-plan-section-heading h4 { margin:0; font-size:13px; }
.day-plan-section-heading span { color:var(--created-muted); font-size:10px; }
.day-plan-items,.day-plan-conflicts__list { display:grid; gap:8px; margin:11px 0 0; padding:0; list-style:none; }
.day-plan-items li { display:grid; grid-template-columns:1fr auto auto; gap:8px; padding-bottom:8px; border-bottom:1px solid var(--created-line); font-size:11px; }
.day-plan-items li span { color:var(--created-muted); }
.day-plan-conflicts__list li { display:flex; gap:7px; color:oklch(49% .12 28); font-size:11px; }
.day-plan-conflicts__list b { flex:none; }
.day-plan-vote__status.is-voting { background:var(--created-blue-soft); color:oklch(45% .07 235); }
.day-plan-vote__status.is-not_passed { background:oklch(93% .04 28); color:oklch(49% .12 28); }
.day-plan-vote__bar { height:5px; overflow:hidden; border-radius:3px; background:var(--created-line); }
.day-plan-vote__bar i { display:block; height:100%; border-radius:inherit; background:var(--created-green); }
.day-plan-vote__notice { color:var(--created-orange-dark) !important; }
.day-plan-vote__actions { display:flex; gap:8px; margin-top:10px; }
.day-plan-vote__actions button { min-height:32px; border:1px solid var(--created-line); border-radius:4px; padding:0 10px; background:transparent; font-size:11px; cursor:pointer; }
.day-plan-vote__confirm { min-height:34px; border:1px solid var(--created-orange); border-radius:4px; padding:0 12px; background:var(--created-orange); color:white; font-size:11px; cursor:pointer; }
.day-plan-vote__confirm:disabled { opacity:.5; cursor:not-allowed; }
.day-plan-vote__confirmed { color:var(--created-green) !important; font-weight:700; }
</style>
