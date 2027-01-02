<script setup lang="ts">
import { computed, ref } from 'vue'
import { deliberationApi } from '../../services/deliberationApi'
import type { DeliberationDetail, DeliberationSnapshot, DeliberationTopicSnapshot, DeliberationVersion, VoteChoice } from '../../types/deliberation'

const props = defineProps<{ groupId: number; items: DeliberationDetail[]; currentUserId: number | null; readonly?: boolean }>()
const emit = defineEmits<{ refresh: []; toast: [message: string] }>()
const expanded = ref<number | null>(null)
const selected = ref<Record<string, number>>({})
const busy = ref<string | null>(null)
const draftTopic = ref<number | null>(null)
const draft = ref('')

const active = computed(() => props.items.find((item) => item.status === 'OPEN') ?? props.items[0] ?? null)
const topics = computed(() => {
  const item = active.value as DeliberationSnapshot | null
  const supplied = item?.topics?.length ? item.topics : []
  if (supplied.length) return supplied
  if (!item) return []
  return [{ id: item.id, name: item.topic, versions: [] }] as DeliberationTopicSnapshot[]
})
const currentVersion = (topic: DeliberationTopicSnapshot) => topic.versions?.[topic.versions.length - 1] ?? null
const votes = (version: (DeliberationVersion & { votes?: Array<{ actorId: number; choice: VoteChoice; actorName?: string; memberName?: string }>; totalMembers?: number }) | null) => version?.votes ?? []
const totalMembers = (topic: DeliberationTopicSnapshot) => currentVersion(topic)?.totalMembers ?? topic.totalMembers ?? 0
const voteCount = (topic: DeliberationTopicSnapshot) => votes(currentVersion(topic)).length
const forCount = (topic: DeliberationTopicSnapshot) => votes(currentVersion(topic)).filter((vote) => vote.choice === 'FOR').length
const progress = (topic: DeliberationTopicSnapshot) => totalMembers(topic) ? Math.min(100, Math.round(voteCount(topic) / totalMembers(topic) * 100)) : 0
const statusLabel = (topic: DeliberationTopicSnapshot) => {
  const version = currentVersion(topic)
  if (!version) return '等待候选方案'
  if (totalMembers(topic) > 0 && forCount(topic) === totalMembers(topic)) return '已达成共识'
  return voteCount(topic) ? '投票中 · 尚未达成共识' : '等待投票'
}
function key(topic: DeliberationTopicSnapshot, version: DeliberationVersion) { return `${topic.id}:${version.id}` }
function choose(topic: DeliberationTopicSnapshot, version: DeliberationVersion, choice: VoteChoice) { selected.value[key(topic, version)] = choice === 'FOR' ? version.id : -version.id }
function choiceFor(topic: DeliberationTopicSnapshot, version: DeliberationVersion) { return selected.value[key(topic, version)] === version.id ? 'FOR' : selected.value[key(topic, version)] === -version.id ? 'AGAINST' : '' }
function toggle(topic: DeliberationTopicSnapshot) { expanded.value = expanded.value === topic.id ? null : topic.id }
function operationKey(prefix: string, topicId: number) { return `tripmate:deliberation:${prefix}:${props.groupId}:${topicId}:${Date.now()}` }
async function submitVote(topic: DeliberationTopicSnapshot, version: DeliberationVersion) {
  const choice = choiceFor(topic, version) as VoteChoice
  if (!active.value || !choice || props.readonly || busy.value) return
  busy.value = `vote:${topic.id}`
  try { await deliberationApi.vote(props.groupId, active.value.id, topic.id, version.id, choice, operationKey('vote', topic.id)); emit('toast', '投票已提交'); emit('refresh') }
  catch (error) { emit('toast', error instanceof Error ? error.message : '投票提交失败') }
  finally { busy.value = null }
}
function beginRediscussion(topic: DeliberationTopicSnapshot) { draftTopic.value = topic.id; draft.value = ''; expanded.value = topic.id }
async function submitVersion(topic: DeliberationTopicSnapshot) {
  if (!active.value || !draft.value.trim() || props.readonly || busy.value) return
  busy.value = `version:${topic.id}`
  try { await deliberationApi.addVersion(props.groupId, active.value.id, topic.id, draft.value.trim(), operationKey('version', topic.id)); draftTopic.value = null; emit('toast', '新版本已加入时间线'); emit('refresh') }
  catch (error) { emit('toast', error instanceof Error ? error.message : '新版本提交失败') }
  finally { busy.value = null }
}
</script>

<template>
  <section class="deliberation-workspace" aria-label="协商与投票工作区" data-testid="deliberation-workspace">
    <div v-if="!topics.length" class="deliberation-workspace__empty">还没有协商话题。</div>
    <ol v-else class="deliberation-timeline">
      <li v-for="topic in topics" :key="topic.id" class="deliberation-topic" :class="{ 'is-current': topic === topics[topics.length - 1] }">
        <span class="deliberation-topic__rail" aria-hidden="true" />
        <article class="deliberation-topic__card">
          <header><div><span class="deliberation-topic__eyebrow">{{ topic === topics[topics.length - 1] ? '当前议题' : '历史议题' }}</span><h4>{{ topic.name || topic.topic || '协商议题' }}</h4></div><span class="deliberation-topic__status">{{ statusLabel(topic) }}</span></header>
          <div v-if="currentVersion(topic)" class="deliberation-version">
            <div class="deliberation-version__meta"><strong>v{{ currentVersion(topic)?.versionNo }}</strong><span>{{ currentVersion(topic)?.content }}</span></div>
            <div class="deliberation-progress" role="progressbar" :aria-valuenow="progress(topic)" aria-valuemin="0" aria-valuemax="100"><i :style="{ width: `${progress(topic)}%` }" /></div>
            <div class="deliberation-progress__caption"><span>已投票 {{ voteCount(topic) }} / {{ totalMembers(topic) || '—' }}</span><span>{{ forCount(topic) }} 人赞成</span></div>
            <button type="button" class="deliberation-roster-toggle" :aria-expanded="expanded === topic.id" @click="toggle(topic)">{{ expanded === topic.id ? '收起逐人投票' : '查看逐人投票' }}</button>
            <div v-if="expanded === topic.id" class="deliberation-roster-wrap">
              <ul class="deliberation-roster" aria-label="逐人投票记录">
                <li v-for="vote in votes(currentVersion(topic))" :key="vote.actorId"><span>{{ vote.actorName || vote.memberName || `成员 ${vote.actorId}` }}</span><strong :class="`is-${vote.choice.toLowerCase()}`">{{ vote.choice === 'FOR' ? '赞成' : vote.choice === 'AGAINST' ? '反对' : '弃权' }}</strong></li>
                <li v-if="!votes(currentVersion(topic)).length" class="is-empty">还没有成员投票</li>
              </ul>
            </div>
            <div v-if="!readonly && topic === topics[topics.length - 1] && statusLabel(topic) !== '已达成共识'" class="deliberation-vote-box">
              <span>选择候选方案后提交</span><div class="deliberation-vote-box__actions"><button type="button" :class="{ selected: choiceFor(topic, currentVersion(topic)!) === 'FOR' }" @click="choose(topic, currentVersion(topic)!, 'FOR')">赞成</button><button type="button" :class="{ selected: choiceFor(topic, currentVersion(topic)!) === 'AGAINST' }" @click="choose(topic, currentVersion(topic)!, 'AGAINST')">反对</button><button type="button" :disabled="busy === `vote:${topic.id}` || !choiceFor(topic, currentVersion(topic)!)" @click="submitVote(topic, currentVersion(topic)!)">提交投票</button></div>
            </div>
          </div>
          <div v-else class="deliberation-version__empty">当前版本尚未生成候选方案。</div>
          <div v-if="!readonly && topic === topics[topics.length - 1]" class="deliberation-topic__footer"><button type="button" class="deliberation-rediscuss" @click="beginRediscussion(topic)">重新讨论</button></div>
          <div v-if="draftTopic === topic.id" class="deliberation-draft"><label>v{{ (currentVersion(topic)?.versionNo ?? 3) + 1 }} 新版本候选<textarea v-model="draft" rows="3" maxlength="500" placeholder="写下新的候选方案…" /></label><div><button type="button" @click="draftTopic = null">取消</button><button type="button" class="is-primary" :disabled="!draft.trim() || busy === `version:${topic.id}`" @click="submitVersion(topic)">加入时间线</button></div></div>
        </article>
      </li>
    </ol>
  </section>
</template>

<style scoped>
.deliberation-workspace{color:var(--created-ink)}.deliberation-workspace__empty{padding:14px 0;color:var(--created-muted);font-size:12px}.deliberation-timeline{display:grid;gap:16px;margin:0;padding:0;list-style:none}.deliberation-topic{position:relative;padding-left:20px}.deliberation-topic__rail{position:absolute;left:5px;top:8px;bottom:-16px;width:1px;background:var(--created-line)}.deliberation-topic:last-child .deliberation-topic__rail{bottom:16px}.deliberation-topic__rail:before{content:'';position:absolute;left:-4px;top:0;width:9px;height:9px;border:2px solid var(--created-green);border-radius:50%;background:var(--created-paper)}.deliberation-topic__card{border:1px solid var(--created-line);border-radius:8px;padding:14px;background:#fff}.deliberation-topic__card header{display:flex;justify-content:space-between;gap:12px;align-items:flex-start}.deliberation-topic__eyebrow{color:var(--created-orange-dark);font-size:10px;font-weight:700}.deliberation-topic__card h4{margin:5px 0 0;font-size:14px}.deliberation-topic__status{color:var(--created-muted);font-size:10px;white-space:nowrap}.deliberation-version{margin-top:13px;padding-top:12px;border-top:1px solid var(--created-line)}.deliberation-version__meta{display:flex;gap:8px;align-items:flex-start;font-size:12px;line-height:1.6}.deliberation-version__meta strong{color:var(--created-orange-dark);font-size:11px}.deliberation-progress{height:6px;margin-top:12px;border-radius:99px;background:var(--created-green-soft);overflow:hidden}.deliberation-progress i{display:block;height:100%;border-radius:inherit;background:var(--created-green)}.deliberation-progress__caption{display:flex;justify-content:space-between;margin-top:6px;color:var(--created-muted);font-size:10px}.deliberation-roster-toggle,.deliberation-vote-box button,.deliberation-rediscuss,.deliberation-draft button{border:1px solid var(--created-line);border-radius:4px;background:transparent;min-height:32px;padding:0 10px;cursor:pointer;color:inherit;font-size:11px}.deliberation-roster-toggle{margin-top:11px}.deliberation-roster-wrap{margin-top:8px}.deliberation-roster{position:relative;display:grid;gap:6px;max-height:132px;overflow-y:auto;margin:0;padding:0 9px 8px 0;list-style:none;scrollbar-width:thin}.deliberation-roster:after{content:'';position:sticky;bottom:0;display:block;height:18px;margin-top:-18px;background:linear-gradient(transparent,#fff);pointer-events:none}.deliberation-roster li{display:flex;justify-content:space-between;gap:10px;padding:6px 0;border-bottom:1px solid #eef1ed;font-size:11px}.deliberation-roster li strong{font-size:10px}.deliberation-roster .is-for{color:var(--created-green)}.deliberation-roster .is-against{color:#ae5b3d}.deliberation-roster .is-abstain,.deliberation-roster .is-empty{color:var(--created-muted)}.deliberation-vote-box{display:grid;gap:8px;margin-top:12px;padding-top:12px;border-top:1px dashed var(--created-line);color:var(--created-muted);font-size:10px}.deliberation-vote-box__actions{display:flex;flex-wrap:wrap;gap:7px}.deliberation-vote-box button.selected{border-color:var(--created-orange);background:#fff2eb;color:var(--created-orange-dark)}.deliberation-vote-box button:last-child,.deliberation-draft .is-primary{background:var(--created-orange);border-color:var(--created-orange);color:#fff}.deliberation-vote-box button:disabled,.deliberation-draft button:disabled{opacity:.5;cursor:not-allowed}.deliberation-topic__footer{display:flex;justify-content:flex-end;margin-top:12px}.deliberation-rediscuss{color:var(--created-orange-dark)}.deliberation-draft{display:grid;gap:9px;margin-top:12px;padding-top:12px;border-top:1px solid var(--created-line)}.deliberation-draft label{display:grid;gap:6px;color:var(--created-muted);font-size:10px}.deliberation-draft textarea{border:1px solid var(--created-line);border-radius:4px;padding:8px;resize:vertical;font:inherit;font-size:12px}.deliberation-draft>div{display:flex;justify-content:flex-end;gap:8px}
</style>
