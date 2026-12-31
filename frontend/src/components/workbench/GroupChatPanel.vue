<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useDiscussion } from '../../composables/useDiscussion'
import { formatMessageTime, messageSenderName, orderMessages } from '../../domain/chatMessages'
import type { GroupMember } from '../../types/group'

const props = defineProps<{ groupId: number; members: GroupMember[]; currentUserId: number | null; status: string }>()
const emit = defineEmits<{ messages: [messages: string[]] }>()

const discussion = useDiscussion(undefined, props.currentUserId)
const { messages, loading, sending, error, draft, failedMessages, load, send } = discussion
const listRef = ref<HTMLElement | null>(null)
const retryAllowed = ref(false)

const membersById = computed(() => new Map(props.members.map((member) => [member.userId, member])))
const ordered = computed(() => orderMessages(messages.value))
const canCompose = computed(() => props.status === 'ACTIVE' && props.currentUserId !== null
  && props.members.some((member) => member.userId === props.currentUserId))

function senderName(senderId: number | null): string {
  return messageSenderName(senderId, membersById.value)
}

function submit() {
  if (canCompose.value) void send(props.groupId)
}

async function retry(item: (typeof failedMessages.value)[number]) {
  if (!canCompose.value || !await discussion.canRetry(props.groupId, props.currentUserId!)) {
    retryAllowed.value = false
    return
  }
  await discussion.retry(props.groupId, item)
}

async function refreshRetryAccess() {
  retryAllowed.value = false
  if (!failedMessages.value.length || !canCompose.value) return
  retryAllowed.value = await discussion.canRetry(props.groupId, props.currentUserId!)
}

onMounted(() => { discussion.setContext(props.groupId, props.currentUserId); void load(props.groupId); void refreshRetryAccess() })
watch(() => [props.groupId, props.currentUserId, props.status], ([id]) => {
  const groupId = Number(id)
  discussion.setContext(groupId, props.currentUserId)
  emit('messages', [])
  if (groupId) { void load(groupId); void refreshRetryAccess() }
})
watch(() => failedMessages.value.map((item) => item.clientMessageId).join(','), () => { void refreshRetryAccess() })
watch(() => ordered.value, (items) => emit('messages', items.map((item) => item.content)), { deep: true, immediate: true })
watch(() => ordered.value.length, async () => {
  await nextTick()
  listRef.value?.scrollTo({ top: listRef.value.scrollHeight, behavior: 'smooth' })
})
</script>

<template>
  <section class="chat" aria-label="活动讨论区">
    <header class="chat__head">
      <h3>活动讨论</h3>
      <span v-if="ordered.length">{{ ordered.length }} 条消息</span>
    </header>
    <div v-if="loading" class="chat__state"><span class="loading-orbit" />正在加载消息…</div>
    <div v-else-if="error && !ordered.length" class="chat__state chat__state--error" role="alert">{{ error }} <button type="button" @click="load(groupId)">重试</button></div>
    <div v-else-if="!ordered.length" class="chat__state">还没有消息，来说点什么吧。</div>
    <ul v-else ref="listRef" class="chat__list">
      <li v-for="message in ordered" :key="message.id" class="chat__message" :class="{ 'is-system': message.senderId === null }">
        <template v-if="message.senderId === null">
          <span class="chat__system">{{ message.content }}</span>
        </template>
        <template v-else>
          <div class="chat__meta"><b>{{ senderName(message.senderId) }}</b><time>{{ formatMessageTime(message.createdAt) }}</time></div>
          <p class="chat__content">{{ message.content }}</p>
        </template>
      </li>
    </ul>
    <ul v-if="failedMessages.length" class="chat__failed" aria-label="发送失败的消息">
      <li v-for="item in failedMessages" :key="item.clientMessageId" class="chat__failed-item">
        <p>{{ item.content }}</p>
        <span role="alert">发送失败：{{ item.error }}</span>
        <div class="chat__failed-actions">
          <button v-if="retryAllowed && canCompose && discussion.isRetryableError(item.error)" type="button" :disabled="sending" @click="retry(item)">重试</button>
          <button type="button" @click="discussion.editFailed(item)">编辑</button>
          <button type="button" @click="discussion.removeFailed(item.clientMessageId)">移除</button>
        </div>
      </li>
    </ul>
    <form class="chat__composer" @submit.prevent="submit">
      <input v-model="draft" :disabled="sending || !canCompose" maxlength="2000" placeholder="说点什么…">
      <button type="submit" :disabled="sending || !canCompose || !draft.trim()">{{ sending ? '发送中…' : '发送' }}</button>
    </form>
    <p v-if="!canCompose" class="chat__readonly" role="note">活动已解散或当前账号不在活动中，讨论区只读。</p>
    <div v-if="error && ordered.length" class="chat__toast" role="alert">{{ error }}</div>
  </section>
</template>

<style scoped>
.chat { display: flex; flex-direction: column; }
.chat__head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px; }
.chat__head h3 { margin: 0; font-size: 14px; }
.chat__head span { color: var(--created-muted); font-size: 10px; }
.chat__state { display: grid; place-items: center; gap: 10px; min-height: 120px; color: var(--created-muted); font-size: 12px; }
.chat__state--error { color: oklch(52% .16 28); }
.chat__state button { border: 1px solid var(--created-line); border-radius: 4px; padding: 5px 10px; background: transparent; cursor: pointer; font-size: 11px; }
.chat__list { list-style: none; margin: 0; padding: 0 4px 8px 0; max-height: 420px; overflow-y: auto; display: flex; flex-direction: column; gap: 14px; }
.chat__message { display: flex; flex-direction: column; gap: 4px; }
.chat__meta { display: flex; align-items: baseline; gap: 8px; }
.chat__meta b { font-size: 12px; }
.chat__meta time { color: var(--created-muted); font-size: 10px; }
.chat__content { margin: 0; font-size: 12px; line-height: 1.7; white-space: pre-wrap; word-break: break-word; }
.chat__message.is-system { align-items: center; padding: 6px 0; }
.chat__system { padding: 3px 10px; border-radius: 10px; background: oklch(93% .015 78); color: var(--created-muted); font-size: 10px; }
.chat__composer { display: flex; gap: 8px; margin-top: 12px; padding-top: 12px; border-top: 1px solid var(--created-line); }
.chat__composer input { flex: 1; min-height: 38px; padding: 0 11px; border: 1px solid var(--created-line); border-radius: 6px; outline: none; font-size: 12px; }
.chat__composer input:focus { border-color: var(--created-orange); box-shadow: 0 0 0 3px oklch(64% .16 42 / .12); }
.chat__composer button { min-height: 38px; padding: 0 14px; border: 0; border-radius: 6px; background: var(--created-orange); color: oklch(99% .01 78); font-size: 12px; font-weight: 600; cursor: pointer; }
.chat__composer button:disabled { opacity: .5; cursor: not-allowed; }
.chat__toast { margin-top: 8px; color: oklch(52% .16 28); font-size: 11px; }
.chat__failed { list-style: none; margin: 0; padding: 8px 0 0; display: grid; gap: 8px; }
.chat__failed-item { border-left: 3px solid oklch(65% .16 28); padding: 8px 10px; background: oklch(97% .025 28); }
.chat__failed-item p { margin: 0 0 4px; font-size: 12px; white-space: pre-wrap; overflow-wrap: anywhere; }
.chat__failed-item > span, .chat__readonly { color: oklch(52% .16 28); font-size: 11px; }
.chat__failed-actions { display: flex; gap: 6px; margin-top: 7px; }
.chat__failed-actions button { padding: 3px 8px; border: 1px solid var(--created-line); border-radius: 4px; background: white; cursor: pointer; font-size: 11px; }
.chat__readonly { margin: 8px 0 0; }
</style>
