<script setup lang="ts">
import { computed, ref } from 'vue'
import { deliberationApi } from '../../services/deliberationApi'
import type { IntentConfirmation, IntentSuggestion, IntentWorkcardState } from '../../types/deliberationIntent'

const props = defineProps<{ groupId: number; messages: string[]; readiness: string }>()
const emit = defineEmits<{ started: [confirmation: IntentConfirmation] }>()

const state = ref<IntentWorkcardState>('idle')
const suggestion = ref<IntentSuggestion | null>(null)
const topic = ref('')
const error = ref('')
const errorPhase = ref<'start' | 'confirm'>('start')
const busy = computed(() => state.value === 'loading' || state.value === 'confirming')
const canStart = computed(() => props.messages.length > 0 && !busy.value && state.value !== 'pending' && state.value !== 'started')

async function start() {
  if (!canStart.value) return
  state.value = 'loading'; error.value = ''
  errorPhase.value = 'start'
  try {
    suggestion.value = await deliberationApi.startIntent(props.groupId, props.messages)
    topic.value = suggestion.value.options[0] || ''
    state.value = 'pending'
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : 'AI 协商暂时不可用'
    errorPhase.value = 'start'
    state.value = 'error'
  }
}

async function confirm() {
  if (!suggestion.value || !topic.value.trim() || busy.value) return
  state.value = 'confirming'; error.value = ''
  try {
    const result = await deliberationApi.confirmIntent(props.groupId, suggestion.value.intentId, topic.value.trim())
    state.value = 'started'
    emit('started', result)
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : '协商启动失败'
    errorPhase.value = 'confirm'
    state.value = 'error'
  }
}

function retry() {
  if (errorPhase.value === 'confirm') return confirm()
  return start()
}
</script>

<template>
  <section class="intent-workcard" aria-label="AI 协商工作卡" data-testid="intent-workcard">
    <header><div><span class="intent-workcard__eyebrow">AI 协商</span><h3>把共同想法变成一次决定</h3></div><span class="intent-workcard__readiness">准备度：{{ readiness }}</span></header>
    <p v-if="state === 'idle'">从活动群聊中整理一个共同议题，确认后再进入共享会话。{{ props.messages.length ? '' : ' 群聊有消息后即可开始。' }}</p>
    <p v-else-if="state === 'loading'" aria-live="polite">正在整理群聊里的共同议题…</p>
    <div v-else-if="state === 'pending' && suggestion" class="intent-workcard__suggestion">
      <span class="intent-workcard__status">待确认</span><h4>{{ suggestion.title }}</h4><p>{{ suggestion.summary }}</p>
      <div v-if="suggestion.options.length" class="intent-workcard__options" aria-label="识别到的共同议题">
        <span>识别到的共同议题</span>
        <button v-for="option in suggestion.options" :key="option" type="button" :class="{ 'is-selected': topic === option }" @click="topic = option">{{ option }}</button>
      </div>
      <label>共同议题<input v-model="topic" maxlength="200" aria-label="共同议题"></label>
      <button type="button" :disabled="busy || !topic.trim()" @click="confirm">开始协商</button>
    </div>
    <p v-else-if="state === 'confirming'" aria-live="polite">正在进入共享协商…</p>
    <div v-else-if="state === 'started'" class="intent-workcard__started"><span class="intent-workcard__status">已开始协商</span><p>共同议题已进入共享会话，接下来可以和同行者一起确认版本与投票。</p></div>
    <div v-else-if="state === 'error'" role="alert" class="intent-workcard__error"><p>{{ error }}</p><button type="button" @click="retry">{{ errorPhase === 'confirm' ? '重试进入共享会话' : '重新识别议题' }}</button></div>
    <div v-if="state === 'idle'" class="intent-workcard__next"><strong>推荐下一步</strong><span>先从最近的群聊消息识别一个共同议题。</span></div>
    <button v-if="state === 'idle'" type="button" class="intent-workcard__primary" :disabled="!canStart" @click="start">从群聊整理议题</button>
  </section>
</template>

<style scoped>
.intent-workcard { border:1px solid var(--created-line); border-radius:8px; padding:18px; background:oklch(99% .01 78); box-shadow:0 10px 24px oklch(34% .03 78 / .05); }
.intent-workcard header { display:flex; justify-content:space-between; gap:12px; align-items:flex-start; }
.intent-workcard h3 { margin:4px 0 0; font:600 17px/1.35 Georgia, 'Noto Serif SC', serif; }
.intent-workcard h4 { margin:10px 0 6px; font-size:14px; }
.intent-workcard p { color:var(--created-muted); font-size:12px; line-height:1.7; }
.intent-workcard__eyebrow { color:var(--created-orange-dark); font-size:10px; font-weight:700; letter-spacing:.1em; }
.intent-workcard__readiness { color:var(--created-muted); font-size:10px; white-space:nowrap; }
.intent-workcard__status { display:inline-block; border-radius:999px; padding:4px 8px; background:var(--created-orange-soft); color:var(--created-orange-dark); font-size:10px; font-weight:700; }
.intent-workcard label { display:grid; gap:5px; margin-top:12px; color:var(--created-muted); font-size:10px; }
.intent-workcard input { min-height:36px; border:1px solid var(--created-line); border-radius:4px; padding:0 9px; background:white; }
.intent-workcard button { min-height:34px; margin-top:12px; border:1px solid var(--created-line); border-radius:4px; padding:0 12px; background:transparent; cursor:pointer; font-size:11px; }
.intent-workcard button:disabled { opacity:.5; cursor:not-allowed; }
.intent-workcard__primary { background:var(--created-orange) !important; border-color:var(--created-orange) !important; color:white; }
.intent-workcard__error { color:oklch(49% .12 28); }
.intent-workcard__error p { color:inherit; }
.intent-workcard__started { border-top:1px solid var(--created-line); margin-top:14px; padding-top:14px; }
.intent-workcard__options { display:grid; gap:6px; margin-top:12px; }
.intent-workcard__options > span { color:var(--created-muted); font-size:10px; }
.intent-workcard__options button { margin-top:0; text-align:left; }
.intent-workcard__options button.is-selected { border-color:var(--created-orange); background:var(--created-orange-soft); color:var(--created-orange-dark); }
.intent-workcard__next { display:grid; gap:3px; margin-top:14px; padding-top:12px; border-top:1px solid var(--created-line); color:var(--created-muted); font-size:11px; }
.intent-workcard__next strong { color:var(--created-ink); font-size:11px; }
</style>
