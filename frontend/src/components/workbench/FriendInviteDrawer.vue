<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { friendsApi, type FriendRelationship } from '../../services/friendsApi'
import { groupApi } from '../../services/groupApi'
import { deriveInviteState, filterInviteCandidates, sortInviteCandidates, type InviteCandidate, type InviteState } from '../../domain/inviteCandidates'
import type { GroupMember } from '../../types/group'

const props = defineProps<{ groupId: number; members: GroupMember[]; open: boolean }>()
const emit = defineEmits<{ close: []; toast: [message: string] }>()

const friends = ref<FriendRelationship[]>([])
const loading = ref(false)
const error = ref('')
const query = ref('')
const batchMode = ref(false)
const batchSending = ref(false)
const drawerRef = ref<HTMLElement | null>(null)
const searchRef = ref<HTMLInputElement | null>(null)
const restoreFocus = ref<HTMLElement | null>(null)
let contextVersion = 0

const pendingIds = ref(new Set<number>())
const joinedIds = ref(new Set<number>())
const selectedIds = ref(new Set<number>())
const failedIds = ref(new Set<number>())
const failedMessages = ref<Record<number, string>>({})
const sendingIds = ref(new Set<number>())

const memberIds = computed(() => new Set(props.members.map((member) => member.userId)))

const candidates = computed<InviteCandidate[]>(() => friends.value.map((friend) => ({
  userId: friend.userId,
  name: friend.remark || friend.nickname || friend.username || `好友 ${friend.userId}`,
  online: friend.online,
})))

const sorted = computed(() => sortInviteCandidates(filterInviteCandidates(candidates.value, query.value)))

function stateOf(userId: number): InviteState {
  return deriveInviteState(userId, new Set([...memberIds.value, ...joinedIds.value]), pendingIds.value)
}

function stateLabel(state: InviteState): string {
  if (state === 'member') return '已在活动中'
  if (state === 'pending') return '等待接受'
  return '邀请'
}

function initial(name: string): string {
  return [...name][0] || '?'
}

function toggleSelect(userId: number) {
  if (stateOf(userId) !== 'invite') return
  const next = new Set(selectedIds.value)
  if (next.has(userId)) next.delete(userId)
  else next.add(userId)
  selectedIds.value = next
}

type SendResult =
  | { kind: 'success' }
  | { kind: 'pending' }
  | { kind: 'member' }
  | { kind: 'failed'; message: string }

async function sendInvite(userId: number, requestContext = contextVersion): Promise<SendResult> {
  sendingIds.value = new Set(sendingIds.value).add(userId)
  try {
    await groupApi.inviteMember(props.groupId, userId)
    if (requestContext !== contextVersion || !props.open) return { kind: 'success' }
    pendingIds.value = new Set(pendingIds.value).add(userId)
    return { kind: 'success' }
  } catch (cause) {
    const message = cause instanceof Error ? cause.message : '邀请失败'
    const code = message.split(':')[0]
    if (requestContext !== contextVersion || !props.open) return { kind: 'failed', message }
    if (code === 'INVITATION_EXISTS') { pendingIds.value = new Set(pendingIds.value).add(userId); return { kind: 'success' } }
    if (code === 'ALREADY_MEMBER') { joinedIds.value = new Set(joinedIds.value).add(userId); return { kind: 'member' } }
    failedIds.value = new Set(failedIds.value).add(userId)
    failedMessages.value = { ...failedMessages.value, [userId]: message }
    return { kind: 'failed', message }
  } finally {
    if (requestContext === contextVersion && props.open) {
      const next = new Set(sendingIds.value)
      next.delete(userId)
      sendingIds.value = next
    }
  }
}

async function inviteOne(userId: number) {
  if (stateOf(userId) !== 'invite' || sendingIds.value.has(userId)) return
  const requestContext = contextVersion
  const result = await sendInvite(userId, requestContext)
  if (requestContext !== contextVersion || !props.open) return
  if (result.kind === 'success') emit('toast', '邀请请求已提交')
  else if (result.kind === 'member') emit('toast', '该好友已在活动中')
  else if (result.kind === 'failed') emit('toast', result.message)
}

async function inviteSelected() {
  if (!selectedIds.value.size || batchSending.value) return
  batchSending.value = true
  const requestContext = contextVersion
  const targets = [...selectedIds.value]
  selectedIds.value = new Set()
  const results = await Promise.all(targets.map((id) => sendInvite(id, requestContext)))
  if (requestContext !== contextVersion || !props.open) { batchSending.value = false; return }
  const ok = results.filter((r) => r.kind === 'success' || r.kind === 'pending' || r.kind === 'member').length
  const failed = results.length - ok
  if (failed === 0) emit('toast', `邀请请求已提交（${ok} 人）`)
  else emit('toast', `成功 ${ok} 人，${failed} 人失败，可重试`)
  batchSending.value = false
}

async function retryFailed() {
  if (!failedIds.value.size || batchSending.value) return
  batchSending.value = true
  const requestContext = contextVersion
  const targets = [...failedIds.value]
  failedIds.value = new Set()
  const results = await Promise.all(targets.map((id) => sendInvite(id, requestContext)))
  if (requestContext !== contextVersion || !props.open) { batchSending.value = false; return }
  const ok = results.filter((r) => r.kind !== 'failed').length
  const failed = results.length - ok
  if (failed === 0) emit('toast', `重试成功 ${ok} 人`)
  else emit('toast', `重试成功 ${ok} 人，${failed} 人仍失败`)
  batchSending.value = false
}

async function loadFriends() {
  const requestContext = ++contextVersion
  selectedIds.value = new Set()
  failedIds.value = new Set()
  failedMessages.value = {}
  pendingIds.value = new Set()
  joinedIds.value = new Set()
  sendingIds.value = new Set()
  batchSending.value = false
  query.value = ''
  batchMode.value = false
  loading.value = true
  error.value = ''
  try {
    const loaded = await friendsApi.listFriends('ACCEPTED')
    if (requestContext !== contextVersion || !props.open) return
    friends.value = loaded
  } catch (cause) {
    if (requestContext !== contextVersion || !props.open) return
    error.value = cause instanceof Error ? cause.message : '好友加载失败'
  } finally {
    if (requestContext === contextVersion) loading.value = false
  }
}

function close() {
  contextVersion += 1
  selectedIds.value = new Set()
  failedIds.value = new Set()
  failedMessages.value = {}
  pendingIds.value = new Set()
  joinedIds.value = new Set()
  sendingIds.value = new Set()
  batchSending.value = false
  query.value = ''
  batchMode.value = false
  emit('close')
}

function onKeydown(event: KeyboardEvent) {
  if (!props.open) return
  if (event.key === 'Escape') { event.preventDefault(); close(); return }
  if (event.key !== 'Tab' || !drawerRef.value) return
  const focusable = [...drawerRef.value.querySelectorAll<HTMLElement>('button:not([disabled]), input:not([disabled]), [tabindex]:not([tabindex="-1"])')]
  if (!focusable.length) return
  const first = focusable[0]
  const last = focusable[focusable.length - 1]
  if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last.focus() }
  else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus() }
}

watch(() => [props.open, props.groupId] as const, async ([value]) => {
  if (value) {
    restoreFocus.value = document.activeElement as HTMLElement | null
    await loadFriends()
    if (!props.open) return
    await nextTick()
    if (!props.open) return
    searchRef.value?.focus()
    document.addEventListener('keydown', onKeydown)
  } else {
    document.removeEventListener('keydown', onKeydown)
    restoreFocus.value?.focus()
    restoreFocus.value = null
  }
}, { immediate: true })
</script>

<template>
  <Teleport to="body">
    <Transition name="invite-drawer">
      <div v-if="open" class="invite-scrim" @click.self="close">
        <aside ref="drawerRef" class="invite-drawer" role="dialog" aria-modal="true" aria-labelledby="invite-drawer-title">
          <header class="invite-drawer__head">
             <h2 id="invite-drawer-title">邀请好友</h2>
            <button type="button" class="invite-drawer__close" aria-label="关闭" @click="close">×</button>
          </header>
          <p class="invite-drawer__sub">从已接受的好友里挑选同行者，在线好友会排在前面。</p>

          <div class="invite-drawer__toolbar">
             <input ref="searchRef" v-model="query" class="invite-drawer__search" placeholder="搜索好友…" aria-label="搜索好友" autocomplete="off">
             <label class="invite-drawer__batch-toggle"><input v-model="batchMode" type="checkbox" aria-label="批量邀请"> 批量邀请</label>
          </div>

          <div v-if="loading" class="invite-drawer__state"><span class="loading-orbit" />正在加载好友…</div>
          <div v-else-if="error" class="invite-drawer__state invite-drawer__state--error" role="alert">{{ error }} <button type="button" @click="loadFriends">重试</button></div>
           <div v-else-if="!friends.length" class="invite-drawer__state" aria-live="polite">暂无可邀请好友。</div>
           <div v-else-if="!sorted.length" class="invite-drawer__state" aria-live="polite">没有匹配的好友。</div>

          <ul v-else class="invite-list">
             <li v-for="friend in sorted" :key="friend.userId" class="invite-row" :class="{ 'is-pending': stateOf(friend.userId) === 'pending', 'is-member': stateOf(friend.userId) === 'member', 'is-failed': failedIds.has(friend.userId) }">
              <label v-if="batchMode && stateOf(friend.userId) === 'invite'" class="invite-row__check">
                 <input type="checkbox" :checked="selectedIds.has(friend.userId)" :aria-label="`选择 ${friend.name}`" @change="toggleSelect(friend.userId)">
              </label>
              <span class="invite-row__dot" :class="{ 'is-online': friend.online }" :title="friend.online ? '在线' : '离线'"></span>
              <span class="invite-row__avatar">{{ initial(friend.name) }}</span>
              <span class="invite-row__name">{{ friend.name }}</span>
               <span class="invite-row__online">{{ friend.online ? '在线' : '离线' }}</span>
               <button v-if="!batchMode && stateOf(friend.userId) === 'invite'" class="invite-row__invite" :aria-label="`邀请 ${friend.name}`" :disabled="sendingIds.has(friend.userId)" @click="inviteOne(friend.userId)">
                {{ sendingIds.has(friend.userId) ? '邀请中…' : '邀请' }}
              </button>
               <span v-else-if="stateOf(friend.userId) !== 'invite'" class="invite-row__tag" :class="`is-${stateOf(friend.userId)}`">{{ stateLabel(stateOf(friend.userId)) }}</span>
               <span v-if="failedIds.has(friend.userId)" class="invite-row__failure" role="status">{{ failedMessages[friend.userId] || '发送失败，可重试' }}</span>
            </li>
          </ul>

          <footer v-if="batchMode && !loading && !error" class="invite-drawer__batchbar">
            <span>已选 {{ selectedIds.size }} 人</span>
             <button class="invite-drawer__primary" :disabled="!selectedIds.size || batchSending" @click="inviteSelected">{{ batchSending ? '发送中…' : `发送 ${selectedIds.size} 个邀请` }}</button>
          </footer>
           <footer v-if="failedIds.size" class="invite-drawer__failedbar" aria-live="polite">
             <span>{{ failedIds.size }} 人邀请失败</span>
             <button class="invite-drawer__ghost" :disabled="batchSending" @click="retryFailed">重试失败的 {{ failedIds.size }} 个</button>
          </footer>
        </aside>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.invite-scrim { position: fixed; inset: 0; z-index: 50; background: oklch(20% .02 60 / .42); }
.invite-drawer { position: absolute; top: 0; right: 0; bottom: 0; width: min(420px, 92vw); display: flex; flex-direction: column; padding: 28px 26px 26px; background: var(--created-paper); box-shadow: -18px 0 40px oklch(20% .03 60 / .18); overflow-y: auto; }
.invite-drawer__head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.invite-drawer__head h2 { margin: 0; font-family: Georgia, 'Noto Serif SC', serif; font-size: 24px; font-weight: 600; letter-spacing: -.02em; }
.invite-drawer__close { display: grid; place-items: center; width: 34px; height: 34px; border: 1px solid var(--created-line); border-radius: 6px; background: transparent; color: var(--created-muted); font-size: 20px; line-height: 1; cursor: pointer; }
.invite-drawer__sub { margin: 10px 0 18px; color: var(--created-muted); font-size: 12px; line-height: 1.8; }
.invite-drawer__toolbar { display: flex; gap: 10px; align-items: center; margin-bottom: 16px; }
.invite-drawer__search { flex: 1; height: 40px; padding: 0 12px; border: 1px solid oklch(84% .025 78); border-radius: 6px; outline: none; background: oklch(99% .01 78); color: var(--created-ink); font-size: 13px; }
.invite-drawer__search:focus { border-color: var(--created-orange); box-shadow: 0 0 0 3px oklch(64% .16 42 / .12); }
.invite-drawer__batch-toggle { display: inline-flex; align-items: center; gap: 5px; color: var(--created-muted); font-size: 11px; white-space: nowrap; cursor: pointer; }
.invite-drawer__state { display: grid; place-items: center; gap: 10px; min-height: 160px; color: var(--created-muted); font-size: 12px; }
.invite-drawer__state--error { color: oklch(52% .16 28); }
.invite-drawer__state button { border: 1px solid var(--created-line); border-radius: 4px; padding: 5px 10px; background: transparent; cursor: pointer; font-size: 11px; }
.invite-list { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; }
.invite-row { display: flex; flex-wrap: wrap; align-items: center; gap: 10px; padding: 11px 0; border-bottom: 1px solid var(--created-line); }
.invite-row__check { display: grid; place-items: center; }
.invite-row__dot { width: 8px; height: 8px; border-radius: 50%; background: oklch(72% .02 70); }
.invite-row__dot.is-online { background: oklch(62% .14 140); }
.invite-row__avatar { display: grid; place-items: center; width: 32px; height: 32px; border-radius: 50%; background: var(--created-ink); color: oklch(99% .01 78); font-size: 12px; font-weight: 800; flex: none; }
.invite-row__name { flex: 1; min-width: 0; font-size: 12px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.invite-row__online { color: var(--created-muted); font-size: 10px; }
.invite-row__invite { min-height: 30px; padding: 0 12px; border: 0; border-radius: 5px; background: var(--created-orange); color: oklch(99% .01 78); font-size: 11px; font-weight: 600; cursor: pointer; }
.invite-row__invite:disabled { opacity: .5; cursor: not-allowed; }
.invite-row__tag { padding: 5px 10px; border-radius: 5px; font-size: 10px; white-space: nowrap; }
.invite-row__tag.is-pending { background: var(--created-orange-soft); color: var(--created-orange-dark); }
.invite-row__tag.is-member { background: var(--created-green-soft); color: oklch(45% .06 145); }
.invite-row.is-member .invite-row__name, .invite-row.is-member .invite-row__online, .invite-row.is-pending .invite-row__online { opacity: .6; }
.invite-row.is-failed { background: oklch(98% .02 28); }
.invite-row__failure { flex-basis: 100%; margin: -3px 0 3px 42px; color: oklch(52% .16 28); font-size: 10px; }
.invite-drawer__batchbar, .invite-drawer__failedbar { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin-top: 16px; padding-top: 14px; border-top: 1px solid var(--created-line); font-size: 11px; color: var(--created-muted); }
.invite-drawer__primary { min-height: 36px; padding: 0 14px; border: 0; border-radius: 6px; background: var(--created-orange); color: oklch(99% .01 78); font-size: 12px; font-weight: 600; cursor: pointer; }
.invite-drawer__primary:disabled { opacity: .5; cursor: not-allowed; }
.invite-drawer__ghost { min-height: 32px; padding: 0 12px; border: 1px solid var(--created-line); border-radius: 5px; background: transparent; color: var(--created-ink); font-size: 11px; cursor: pointer; }
.invite-drawer__failedbar span { color: oklch(52% .16 28); }
.invite-drawer button:focus-visible, .invite-drawer input:focus-visible { outline: 3px solid oklch(64% .16 42 / .35); outline-offset: 2px; }
.invite-drawer-enter-active, .invite-drawer-leave-active { transition: opacity .22s ease; }
.invite-drawer-enter-active .invite-drawer, .invite-drawer-leave-active .invite-drawer { transition: transform .26s ease; }
.invite-drawer-enter-from, .invite-drawer-leave-to { opacity: 0; }
.invite-drawer-enter-from .invite-drawer, .invite-drawer-leave-to .invite-drawer { transform: translateX(100%); }
@media (prefers-reduced-motion: reduce) {
  .invite-drawer-enter-active, .invite-drawer-leave-active,
  .invite-drawer-enter-active .invite-drawer, .invite-drawer-leave-active .invite-drawer { transition: none; }
}
</style>
