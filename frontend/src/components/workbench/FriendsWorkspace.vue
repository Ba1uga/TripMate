<script setup lang="ts">
import { computed, onMounted, onBeforeUnmount, ref } from 'vue'
import { friendsApi } from '../../services/friendsApi'
import type { FriendRelationship, FriendUserMatch } from '../../services/friendsApi'
import { useFriendsWorkspace } from '../../composables/useFriendsWorkspace'
import '../../styles/friends-reference.css'
defineEmits<{ toast: [message: string] }>()
const { friends, query, filter, draft, detailsOpen, usingFallback, error, selected, visibleFriends, load, startPresenceRefresh, stopPresenceRefresh, selectFriend, sendMessage, togglePinned, toggleMuted, saveRemark } = useFriendsWorkspace()
const addQuery = ref('')
const searchResults = ref<FriendUserMatch[]>([])
const incoming = ref<FriendRelationship[]>([])
const outgoing = ref<FriendRelationship[]>([])
const addOpen = ref(false)
const requestsOpen = ref(false)
const requestTab = ref<'incoming' | 'outgoing'>('incoming')
const sortRecent = ref(true)
const chatOpen = ref(false)
const actionError = ref('')
const actionBusy = ref(false)
const remarkDraft = ref('')
const remarkEditing = ref(false)
function beginRemarkEdit() { remarkDraft.value = selected.value?.name || ''; remarkEditing.value = true }
async function commitRemark() { try { await saveRemark(remarkDraft.value); remarkEditing.value = false } catch (cause) { actionError.value = actionMessage(cause, '备注保存失败') } }
function actionMessage(cause: unknown, fallback: string) {
  const message = cause instanceof Error ? cause.message : ''
  if (/UNAUTHORIZED|401|请先登录/i.test(message)) return '请先登录，再使用好友搜索和申请功能。'
  return message || fallback
}
const orderedFriends = computed(() => [...visibleFriends.value].sort((a, b) => {
  const pinned = Number(b.pinned) - Number(a.pinned)
  if (pinned) return pinned
  if (!sortRecent.value) return a.name.localeCompare(b.name, 'zh-CN')
  if (a.time === '刚刚' || b.time === '刚刚') return a.time === '刚刚' ? -1 : 1
  if (a.updatedAt && b.updatedAt) return new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime()
  return 0
}))
async function searchUsers() { if (!addQuery.value.trim()) return; actionBusy.value = true; actionError.value = ''; try { searchResults.value = await friendsApi.searchUsers(addQuery.value.trim()) } catch (cause) { actionError.value = actionMessage(cause, '搜索失败，请稍后重试') } finally { actionBusy.value = false } }
async function sendRequest(userId: number) { actionBusy.value = true; actionError.value = ''; try { await friendsApi.sendFriendRequest(userId); await searchUsers() } catch (cause) { actionError.value = actionMessage(cause, '申请发送失败') } finally { actionBusy.value = false } }
async function loadRequests() { actionError.value = ''; try { const [received, sent] = await Promise.all([friendsApi.listFriendRequests('INCOMING'), friendsApi.listFriendRequests('OUTGOING')]); incoming.value = received; outgoing.value = sent } catch (cause) { actionError.value = actionMessage(cause, '好友申请加载失败') } }
async function acceptRequest(id: number) { actionBusy.value = true; try { await friendsApi.acceptFriendRequest(id); await loadRequests(); await load() } finally { actionBusy.value = false } }
async function rejectRequest(id: number) { actionBusy.value = true; try { await friendsApi.rejectFriendRequest(id); await loadRequests() } finally { actionBusy.value = false } }
async function resolveRequest(action: 'accept' | 'reject', id: number) { try { if (action === 'accept') await acceptRequest(id); else await rejectRequest(id); actionError.value = '' } catch (cause) { actionError.value = actionMessage(cause, '好友申请操作失败') } }
async function cancelRequest(id: number) { actionBusy.value = true; try { await friendsApi.cancelFriendRequest(id); await loadRequests() } catch (cause) { actionError.value = actionMessage(cause, '撤回申请失败') } finally { actionBusy.value = false } }
function openFriend(friend: Parameters<typeof selectFriend>[0]) { selectFriend(friend); chatOpen.value = true }
onMounted(() => { void load(); startPresenceRefresh(); loadRequests().catch(() => undefined) })
onBeforeUnmount(stopPresenceRefresh)
</script>
<template>
  <section class="friends-workspace" aria-label="好友工作区">
    <aside class="friends-list-card" :class="{ 'is-hidden-mobile': chatOpen }">
      <div class="friends-list-head">
        <div class="friends-brandline"><a class="friends-brand" href="#friends" aria-label="TripMate 好友"><img src="/assets/tripmate-logo.png" alt="TripMate" /></a><div class="friends-head-actions"><button class="friends-icon-button" type="button" aria-label="添加好友" title="添加好友" @click="addOpen = !addOpen; requestsOpen = false"><svg viewBox="0 0 24 24"><path d="M12 5v14M5 12h14" /></svg></button><button class="friends-icon-button" type="button" aria-label="好友申请" title="好友申请" @click="requestsOpen = !requestsOpen; addOpen = false; loadRequests()"><svg viewBox="0 0 24 24"><path d="M16 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="10" cy="7" r="4"/><path d="M19 8v6m-3-3h6"/></svg><b v-if="incoming.length">{{ incoming.length }}</b></button></div></div>
        <div class="workbench-eyebrow">YOUR PEOPLE, YOUR ROUTE</div><div class="friends-title-row"><h1>好友</h1><span>{{ friends.length }} 位同行者</span></div><p>一起出发的人，都从这里找到。</p><p v-if="usingFallback" class="friends-status" role="status" hidden>{{ error || '当前使用演示数据；好友 API 尚未启用。' }}</p><label class="friends-search-wrap"><svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="11" cy="11" r="7"/><path d="m16 16 4 4"/></svg><input v-model="query" class="friends-search" type="search" placeholder="搜名字或最近聊过的内容" aria-label="搜索好友" /></label>
        <section v-if="addOpen" class="friends-action-panel" aria-label="添加好友"><div class="friends-panel-title"><strong>添加好友</strong><button type="button" aria-label="关闭添加好友" @click="addOpen = false">×</button></div><form class="friends-add-form" @submit.prevent="searchUsers"><input v-model="addQuery" placeholder="搜索用户名或昵称" aria-label="搜索用户名或昵称" /><button type="submit" :disabled="actionBusy">{{ actionBusy ? '搜索中' : '搜索' }}</button></form><p v-if="actionError" class="friends-panel-error" role="alert">{{ actionError }}</p><p v-else-if="!searchResults.length" class="friends-panel-hint">输入用户名或昵称，找到想一起出发的人。</p><div v-for="person in searchResults" :key="person.userId" class="friends-result"><span class="friends-result-avatar">{{ (person.nickname || person.username || '?')[0] }}</span><span><b>{{ person.nickname || person.username }}</b><small>@{{ person.username }}</small></span><button type="button" :disabled="actionBusy || person.status === 'PENDING' || person.status === 'ACCEPTED'" @click="sendRequest(person.userId)">{{ person.status === 'PENDING' ? '已申请' : person.status === 'ACCEPTED' ? '已是好友' : '添加' }}</button></div></section>
        <section v-if="requestsOpen" class="friends-action-panel" aria-label="好友申请"><div class="friends-panel-title"><strong>好友申请</strong><button type="button" aria-label="关闭好友申请" @click="requestsOpen = false">×</button></div><div class="friends-request-tabs" role="tablist"><button type="button" role="tab" :aria-selected="requestTab === 'incoming'" :class="{ active: requestTab === 'incoming' }" @click="requestTab = 'incoming'">收到的申请 <b>{{ incoming.length }}</b></button><button type="button" role="tab" :aria-selected="requestTab === 'outgoing'" :class="{ active: requestTab === 'outgoing' }" @click="requestTab = 'outgoing'">我发出的 <b>{{ outgoing.length }}</b></button></div><p v-if="actionError" class="friends-panel-error" role="alert">{{ actionError }}</p><template v-if="requestTab === 'incoming'"><div v-if="!incoming.length && !actionError" class="friends-panel-hint">暂时没有新的好友申请。</div><div v-for="request in incoming" :key="request.id" class="friends-result"><span class="friends-result-avatar">{{ (request.nickname || request.username || '?')[0] }}</span><span><b>{{ request.nickname || request.username }}</b><small>申请添加你为好友</small></span><div class="friends-request-actions"><button type="button" @click="resolveRequest('accept', request.id)">接受</button><button type="button" class="quiet" @click="resolveRequest('reject', request.id)">忽略</button></div></div></template><template v-else><div v-if="!outgoing.length && !actionError" class="friends-panel-hint">还没有发出好友申请。</div><div v-for="request in outgoing" :key="request.id" class="friends-result"><span class="friends-result-avatar">{{ (request.nickname || request.username || '?')[0] }}</span><span><b>{{ request.nickname || request.username }}</b><small>等待对方回应</small></span><button type="button" class="quiet" @click="cancelRequest(request.id)">撤回</button></div></template></section>
      </div>
      <div class="friends-filters" role="tablist"><button v-for="item in [{ key: 'all', label: '全部', count: friends.length }, { key: 'unread', label: '未读', count: friends.filter(f => f.unread).length }, { key: 'online', label: '在线', count: friends.filter(f => f.online).length }]" :key="item.key" type="button" :class="{ active: filter === item.key }" @click="filter = item.key as typeof filter">{{ item.label }} <b>{{ item.count }}</b></button></div>
      <div class="friends-sortline"><span>最近聊天</span><button type="button" @click="sortRecent = !sortRecent">{{ sortRecent ? '最近活动' : '最近聊天' }}⌄</button></div>
      <div class="friends-list" role="listbox" aria-label="好友列表"><button v-for="(friend, index) in orderedFriends" :key="friend.id" type="button" class="friend-row" :class="[`friend-avatar-tone-${index % 4}`, { active: selected?.id === friend.id }]" @click="openFriend(friend)"><span class="friend-avatar" :class="{ offline: !friend.online }">{{ friend.initial }}</span><span class="friend-copy"><strong>{{ friend.name }}</strong><span>{{ friend.preview }}</span></span><span class="friend-meta"><small>{{ friend.time }}</small><small v-if="friend.pinned" class="friend-pin">置顶</small><b v-if="friend.unread">{{ friend.unread }}</b></span></button><p v-if="!visibleFriends.length" class="friends-empty">没有找到这位同行者<br />试试换个名字或筛选条件。</p></div>
      <div class="friends-list-foot"><span aria-hidden="true">⌁</span>把下一段旅程，和想同行的人慢慢定下来。</div>
    </aside>
    <section class="conversation-card" v-if="selected" :class="{ 'is-visible-mobile': chatOpen }">
      <header class="conversation-head"><button class="friends-mobile-back" type="button" aria-label="返回好友列表" @click="chatOpen = false">‹</button><div class="conversation-person"><span class="friend-avatar">{{ selected.initial }}</span><div><strong>{{ selected.name }}</strong><span>{{ selected.online ? '在线' : `最近活跃 · ${selected.time}` }} · {{ selected.trip }}</span></div></div><div class="conversation-tools"><button type="button" aria-label="置顶聊天" @click="togglePinned">⌖</button><button type="button" aria-label="好友详情" @click="detailsOpen = true">i</button></div></header>
      <div class="conversation-messages"><div class="day-note">今天 · 10 月 12 日</div><div v-for="(message, index) in selected.messages" :key="`${message.time}-${index}`" class="message-line" :class="{ mine: message.from === 'me' }"><div class="message-bubble">{{ message.text }}<small>{{ message.time }}<span v-if="message.from === 'me' && message.read"> · 已读</span></small></div></div><div class="journey-note">你们都在 <b>{{ selected.trip }}</b> 里 · 计划还在继续</div></div>
      <form class="conversation-composer" @submit.prevent="sendMessage"><input v-model="draft" placeholder="写下你想说的话…" aria-label="消息内容" /><button type="submit">发送</button></form>
      <aside v-if="detailsOpen" class="friend-detail" aria-label="好友详情"><div class="detail-head"><strong>同行者资料</strong><button type="button" aria-label="关闭详情" @click="detailsOpen = false">×</button></div><div class="detail-profile"><span class="friend-avatar">{{ selected.initial }}</span><h2>{{ selected.name }}</h2><p>{{ selected.online ? '现在在线' : `最近活跃 · ${selected.time}` }}</p><button type="button" class="quiet" @click="beginRemarkEdit">编辑备注</button><div v-if="remarkEditing" class="remark-editor"><input v-model="remarkDraft" maxlength="50" aria-label="好友备注" @keyup.enter="commitRemark" /><button type="button" @click="commitRemark">保存</button><button type="button" class="quiet" @click="remarkEditing = false">取消</button></div></div><section><div class="detail-kicker">一起计划的旅程</div><strong>{{ selected.trip }}</strong><p>{{ selected.tripMeta }}</p></section><section><div class="detail-kicker">旅行偏好</div><div class="detail-tags"><span v-for="tag in selected.tags" :key="tag">{{ tag }}</span></div></section><button class="detail-action" type="button" @click="toggleMuted">{{ selected.muted ? '◖　已开启免打扰' : '◖　免打扰' }}</button></aside>
    </section>
  </section>
</template>
