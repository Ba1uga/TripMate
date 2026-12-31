<script setup lang="ts">
import { computed, ref, watch } from 'vue'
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

const pendingIds = ref(new Set<number>())
const joinedIds = ref(new Set<number>())
const selectedIds = ref(new Set<number>())
const failedIds = ref(new Set<number>())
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
  if (selectedIds.value.has(userId)) selectedIds.value.delete(userId)
  else selectedIds.value.add(userId)
}

type SendResult =
  | { kind: 'success' }
  | { kind: 'pending' }
  | { kind: 'member' }
  | { kind: 'failed'; message: string }

async function sendInvite(userId: number): Promise<SendResult> {
  sendingIds.value.add(userId)
  try {
    await groupApi.inviteMember(props.groupId, userId)
    pendingIds.value.add(userId)
    return { kind: 'success' }
  } catch (cause) {
    const message = cause instanceof Error ? cause.message : '邀请失败'
    const code = message.split(':')[0]
    if (code === 'INVITATION_EXISTS') { pendingIds.value.add(userId); return { kind: 'pending' } }
    if (code === 'ALREADY_MEMBER') { joinedIds.value.add(userId); return { kind: 'member' } }
    failedIds.value.add(userId)
    return { kind: 'failed', message }
  } finally {
    sendingIds.value.delete(userId)
  }
}

async function inviteOne(userId: number) {
  if (stateOf(userId) !== 'invite' || sendingIds.value.has(userId)) return
  const result = await sendInvite(userId)
  if (result.kind === 'success') emit('toast', '邀请已发送')
  else if (result.kind === 'pending') emit('toast', '该好友已有待处理邀请')
  else if (result.kind === 'member') emit('toast', '该好友已在活动中')
  else emit('toast', result.message)
}

async function inviteSelected() {
  if (!selectedIds.value.size || batchSending.value) return
  batchSending.value = true
  const targets = [...selectedIds.value]
  selectedIds.value.clear()
  const results = await Promise.all(targets.map((id) => sendInvite(id)))
  const ok = results.filter((r) => r.kind === 'success' || r.kind === 'pending' || r.kind === 'member').length
  const failed = results.length - ok
  if (failed === 0) emit('toast', `已向 ${ok} 位好友发送邀请`)
  else emit('toast', `成功 ${ok} 人，${failed} 人失败，可重试`)
  batchSending.value = false
}

async function retryFailed() {
  if (!failedIds.value.size || batchSending.value) return
  batchSending.value = true
  const targets = [...failedIds.value]
  failedIds.value.clear()
  const results = await Promise.all(targets.map((id) => sendInvite(id)))
  const ok = results.filter((r) => r.kind !== 'failed').length
  const failed = results.length - ok
  if (failed === 0) emit('toast', `重试成功 ${ok} 人`)
  else emit('toast', `重试成功 ${ok} 人，${failed} 人仍失败`)
  batchSending.value = false
}

async function loadFriends() {
  loading.value = true
  error.value = ''
  try {
    friends.value = await friendsApi.listFriends('ACCEPTED')
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : '好友加载失败'
  } finally {
    loading.value = false
  }
}

function close() {
  if (batchSending.value) return
  selectedIds.value.clear()
  failedIds.value.clear()
  query.value = ''
  batchMode.value = false
  emit('close')
}

watch(() => props.open, (value) => { if (value) void loadFriends() }, { immediate: true })
</script>

<template>
  <Teleport to="body">
    <Transition name="invite-drawer">
      <div v-if="open" class="invite-scrim" @click.self="close">
        <aside class="invite-drawer" role="dialog" aria-modal="true" aria-label="邀请好友">
          <header class="invite-drawer__head">
            <h2>邀请好友</h2>
            <button type="button" class="invite-drawer__close" aria-label="关闭" @click="close">×</button>
          </header>
          <p class="invite-drawer__sub">从已接受的好友里挑选同行者，在线好友会排在前面。</p>

          <div class="invite-drawer__toolbar">
            <input v-model="query" class="invite-drawer__search" placeholder="搜索好友…" autocomplete="off">
            <label class="invite-drawer__batch-toggle"><input type="checkbox" v-model="batchMode"> 批量邀请</label>
          </div>

          <div v-if="loading" class="invite-drawer__state"><span class="loading-orbit" />正在加载好友…</div>
          <div v-else-if="error" class="invite-drawer__state invite-drawer__state--error" role="alert">{{ error }} <button type="button" @click="loadFriends">重试</button></div>
          <div v-else-if="!sorted.length" class="invite-drawer__state">没有可邀请的好友。</div>

          <ul v-else class="invite-list">
            <li v-for="friend in sorted" :key="friend.userId" class="invite-row" :class="{ 'is-pending': stateOf(friend.userId) === 'pending', 'is-member': stateOf(friend.userId) === 'member' }">
              <label v-if="batchMode && stateOf(friend.userId) === 'invite'" class="invite-row__check">
                <input type="checkbox" :checked="selectedIds.has(friend.userId)" @change="toggleSelect(friend.userId)">
              </label>
              <span class="invite-row__dot" :class="{ 'is-online': friend.online }" :title="friend.online ? '在线' : '离线'"></span>
              <span class="invite-row__avatar">{{ initial(friend.name) }}</span>
              <span class="invite-row__name">{{ friend.name }}</span>
              <span class="invite-row__online">{{ friend.online ? '在线' : '离线' }}</span>
              <button v-if="!batchMode && stateOf(friend.userId) === 'invite'" class="invite-row__invite" :disabled="sendingIds.has(friend.userId)" @click="inviteOne(friend.userId)">
                {{ sendingIds.has(friend.userId) ? '邀请中…' : '邀请' }}
              </button>
              <span v-else-if="stateOf(friend.userId) !== 'invite'" class="invite-row__tag" :class="`is-${stateOf(friend.userId)}`">{{ stateLabel(stateOf(friend.userId)) }}</span>
            </li>
          </ul>

          <footer v-if="batchMode && !loading && !error" class="invite-drawer__batchbar">
            <span>已选 {{ selectedIds.size }} 人</span>
            <button class="invite-drawer__primary" :disabled="!selectedIds.size || batchSending" @click="inviteSelected">{{ batchSending ? '发送中…' : '发送邀请' }}</button>
          </footer>
          <footer v-if="failedIds.size" class="invite-drawer__failedbar">
            <span>{{ failedIds.size }} 人邀请失败</span>
            <button class="invite-drawer__ghost" :disabled="batchSending" @click="retryFailed">重试失败项</button>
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
.invite-row { display: flex; align-items: center; gap: 10px; padding: 11px 0; border-bottom: 1px solid var(--created-line); }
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
.invite-drawer__batchbar, .invite-drawer__failedbar { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin-top: 16px; padding-top: 14px; border-top: 1px solid var(--created-line); font-size: 11px; color: var(--created-muted); }
.invite-drawer__primary { min-height: 36px; padding: 0 14px; border: 0; border-radius: 6px; background: var(--created-orange); color: oklch(99% .01 78); font-size: 12px; font-weight: 600; cursor: pointer; }
.invite-drawer__primary:disabled { opacity: .5; cursor: not-allowed; }
.invite-drawer__ghost { min-height: 32px; padding: 0 12px; border: 1px solid var(--created-line); border-radius: 5px; background: transparent; color: var(--created-ink); font-size: 11px; cursor: pointer; }
.invite-drawer__failedbar span { color: oklch(52% .16 28); }
.invite-drawer-enter-active, .invite-drawer-leave-active { transition: opacity .22s ease; }
.invite-drawer-enter-active .invite-drawer, .invite-drawer-leave-active .invite-drawer { transition: transform .26s ease; }
.invite-drawer-enter-from, .invite-drawer-leave-to { opacity: 0; }
.invite-drawer-enter-from .invite-drawer, .invite-drawer-leave-to .invite-drawer { transform: translateX(100%); }
</style>
