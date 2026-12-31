import { computed, ref } from 'vue'
import { deliberationApi } from '../services/deliberationApi'
import type { DeliberationCardState, DeliberationDetail, DeliberationState, DeliberationVote, DeliberationVersion, DeliberationIntentSuggestion } from '../types/deliberation'

export function useDeliberation(groupId: number) {
  const detail = ref<DeliberationDetail | null>(null)
  const error = ref('')
  const loading = ref(false)
  const intent = ref<DeliberationIntentSuggestion | null>(null)
  const cardState = computed<DeliberationCardState>(() => loading.value ? 'loading' : error.value ? 'error' : detail.value ? 'ready' : 'empty')

  async function run<T>(action: () => Promise<T>): Promise<T | undefined> {
    loading.value = true
    error.value = ''
    try { return await action() } catch (cause) { error.value = cause instanceof Error ? cause.message : '协商服务暂时不可用' } finally { loading.value = false }
  }

  async function load(id: number) { const value = await run(() => deliberationApi.get(groupId, id)); if (value) detail.value = value; return value }
  async function create(topic: string) { const value = await run(() => deliberationApi.create(groupId, topic)); if (value) detail.value = value; return value }
  async function updateState(status: DeliberationState) { if (!detail.value) return; const value = await run(() => deliberationApi.state(groupId, detail.value!.id, status)); if (value) detail.value = value; return value }
  async function addVersion(topicId: number, content: string): Promise<DeliberationVersion | undefined> { return run(() => deliberationApi.addVersion(groupId, detail.value!.id, topicId, content)) }
  async function vote(topicId: number, versionId: number, choice: DeliberationVote['choice']): Promise<DeliberationVote | undefined> { return run(() => deliberationApi.vote(groupId, detail.value!.id, topicId, versionId, choice)) }
  async function startIntent(recentMessages: string[]) { const value = await run(() => deliberationApi.startIntent(groupId, recentMessages)); if (value) intent.value = value; return value }
  async function confirmIntent(topic: string) { if (!intent.value) return; const value = await run(() => deliberationApi.confirmIntent(groupId, intent.value!.intentId, topic)); if (value) detail.value = await deliberationApi.get(groupId, value.deliberationId); return value }
  return { detail, intent, error, loading, cardState, load, create, updateState, addVersion, vote, startIntent, confirmIntent }
}
