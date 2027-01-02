<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import ActionQueue from './ActionQueue.vue'
import ActivityFeed from './ActivityFeed.vue'
import FriendsWorkspace from './FriendsWorkspace.vue'
import GroupsWorkspace from './GroupsWorkspace.vue'
import ParticipatingWorkspacePrototype from './ParticipatingWorkspacePrototype.vue'
import FriendRequestInbox from './FriendRequestInbox.vue'
import JourneyCard from './JourneyCard.vue'
import MemberPanel from './MemberPanel.vue'
import ToastRegion from './ToastRegion.vue'
import WorkbenchSidebar from './WorkbenchSidebar.vue'
import WorkbenchTopBar from './WorkbenchTopBar.vue'
import { authApi } from '../../services/authApi'
import { useWorkbench } from '../../composables/useWorkbench'
import type { User } from '../../types/auth'
import type { WorkbenchNavItem } from '../../types/workbench'

const navItems: WorkbenchNavItem[] = [{ key: 'home', label: '首页' }, { key: 'friends', label: '好友' }, { key: 'joined', label: '参与活动' }, { key: 'created', label: '发起活动' }, { key: 'messages', label: '消息', unread: 3 }, { key: 'settings', label: '设置' }]
const { snapshot, activeNav, loading, error, toast, busyActionIds, queueCount, load, selectNav, resolveAction, openPreferences, openCreateActivity, showToast } = useWorkbench()
const isReady = computed(() => Boolean(snapshot.value))
const currentUser = ref<User | null>(null)
const userForTopBar = computed(() => {
  const user = currentUser.value
  if (!user) return { name: '正在读取账户…', email: '', initial: 'T' }
  const name = user.nickname || user.username || 'TripMate 用户'
  return { name, email: user.username ? `@${user.username}` : '', initial: [...name][0] || 'T' }
})
async function loadCurrentUser() {
  const token = localStorage.getItem('tripmate_token') || sessionStorage.getItem('tripmate_token')
  if (!token) { window.location.hash = '#/auth'; return }
  try {
    currentUser.value = await authApi.me(token)
  } catch (cause) {
    const message = cause instanceof Error ? cause.message : ''
    if (/401|UNAUTHORIZED|请先登录/i.test(message)) {
      localStorage.removeItem('tripmate_token')
      sessionStorage.removeItem('tripmate_token')
      window.location.hash = '#/auth'
    }
  }
}
const joinedId = ref<number | null>(null)
const createdId = ref<number | null>(null)
function syncWorkspaceRoute() {
  const joined = window.location.hash.match(/^#\/joined(?:\/(\d+))?$/)
  const created = window.location.hash.match(/^#\/created(?:\/(\d+))?$/)
  const messages = window.location.hash === '#/messages'
  joinedId.value = joined?.[1] ? Number(joined[1]) : null
  createdId.value = created?.[1] ? Number(created[1]) : null
  if (joined) selectNav('joined')
  else if (created) selectNav('created')
  else if (messages) selectNav('messages')
  else if (activeNav.value === 'joined' || activeNav.value === 'created' || activeNav.value === 'messages') selectNav('home')
}
function navigate(key: WorkbenchNavItem['key']) {
  if (key === 'joined') { window.location.hash = '#/joined'; return }
  if (key === 'created') { window.location.hash = '#/created'; return }
  if (key === 'messages') { window.location.hash = '#/messages'; return }
  selectNav(key)
  if (/^#\/(joined|created)(\/\d+)?$/.test(window.location.hash)) window.location.hash = '#/'
}
syncWorkspaceRoute()
onMounted(() => { window.addEventListener('hashchange', syncWorkspaceRoute); void loadCurrentUser(); void load() })
onBeforeUnmount(() => window.removeEventListener('hashchange', syncWorkspaceRoute))
</script>

<template>
  <div class="workbench-view" :class="{ 'workbench-view--friends': activeNav === 'friends' }">
    <WorkbenchSidebar :items="navItems" :active-key="activeNav" @select="navigate" />
    <main class="workbench-main">
      <WorkbenchTopBar :active-key="activeNav" :user="userForTopBar" />
      <FriendRequestInbox v-if="activeNav === 'messages'" />
      <FriendsWorkspace v-else-if="activeNav === 'friends'" @toast="(message) => showToast(message)" />
       <GroupsWorkspace v-else-if="activeNav === 'created'" :selected-id="createdId" :current-user-id="currentUser?.id ?? null" @toast="(message) => showToast(message)" />
       <ParticipatingWorkspacePrototype v-else-if="activeNav === 'joined'" :selected-id="joinedId" :current-user-id="currentUser?.id ?? null" />
      <template v-else-if="isReady && snapshot">
        <section class="workbench-intro"><div><h1>一起把下一段旅程定下来。</h1><p>先看共同进度，再处理真正需要你决定的事情。</p></div><button class="secondary-button" type="button" @click="openCreateActivity">＋ 发起活动</button></section>
        <section class="workbench-grid"><JourneyCard :journey="snapshot.journey" @continue="openPreferences" /><ActionQueue :actions="snapshot.actions" :queue-count="queueCount" :busy-ids="busyActionIds" @resolve="resolveAction" /></section>
        <section class="workbench-lower"><MemberPanel :members="snapshot.journey.members" /><ActivityFeed :items="snapshot.activity" /></section>
      </template>
      <section v-else-if="loading" class="workbench-state"><span class="loading-orbit" />正在整理共同旅程…</section>
      <section v-else class="workbench-state workbench-state--error"><strong>{{ error || '工作台暂时无法打开' }}</strong><button class="secondary-button" type="button" @click="load">重新加载</button></section>
    </main>
    <ToastRegion :message="toast" />
  </div>
</template>
