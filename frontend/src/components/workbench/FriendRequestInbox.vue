<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { notificationsApi } from '../../services/notificationsApi'
import type { NotificationId, NotificationItem } from '../../services/notificationsApi'
import '../../styles/friend-request-inbox.css'

type Filter = 'PENDING' | 'ALL'

const filter = ref<Filter>('PENDING')
const items = ref<NotificationItem[]>([])
const selectedId = ref<NotificationId | null>(null)
const loading = ref(true)
const refreshing = ref(false)
const error = ref('')
const counts = ref({ unread: 0, unhandled: 0 })
const busyKey = ref<string | null>(null)
const actionErrors = ref<Record<string, string>>({})
const toast = ref('')
let toastTimer: ReturnType<typeof setTimeout> | undefined

const selected = computed(() => items.value.find((item) => String(item.notificationId) === String(selectedId.value)) || null)
const hasList = computed(() => items.value.length > 0)
const selectedIsPending = computed(() => selected.value && !selected.value.handledAt && selected.value.requestStatus.toUpperCase() === 'PENDING')

function keyOf(item: NotificationItem) { return String(item.notificationId) }
function initials(item: NotificationItem) { return (item.nickname || item.username || '?').trim().slice(0, 1).toUpperCase() }
function displayName(item: NotificationItem) { return item.nickname || item.username || 'TripMate 用户' }
function isPending(item: NotificationItem) { return !item.handledAt && item.requestStatus.toUpperCase() === 'PENDING' }
function statusLabel(item: NotificationItem) {
  const status = item.requestStatus.toUpperCase()
  if (status === 'ACCEPTED') return '已接受'
  if (status === 'REJECTED' || status === 'DECLINED') return '已拒绝'
  return '待处理'
}
function relativeTime(value: string) {
  const time = new Date(value).getTime()
  if (!Number.isFinite(time)) return '刚刚'
  const seconds = Math.max(0, Math.floor((Date.now() - time) / 1000))
  if (seconds < 60) return '刚刚'
  if (seconds < 3600) return `${Math.floor(seconds / 60)} 分钟前`
  if (seconds < 86400) return `${Math.floor(seconds / 3600)} 小时前`
  if (seconds < 604800) return `${Math.floor(seconds / 86400)} 天前`
  return new Intl.DateTimeFormat('zh-CN', { month: 'numeric', day: 'numeric' }).format(new Date(value))
}
function showToast(message: string) {
  toast.value = message
  if (toastTimer) clearTimeout(toastTimer)
  toastTimer = setTimeout(() => { toast.value = '' }, 3200)
}
function actionMessage(_cause: unknown) { return '操作失败，请重试' }

async function load(nextFilter = filter.value, manual = false) {
  if (manual) refreshing.value = true
  else if (!items.value.length) loading.value = true
  error.value = ''
  try {
    const [listResult, countsResult] = await Promise.allSettled([notificationsApi.list(nextFilter), notificationsApi.counts()])
    if (listResult.status === 'fulfilled') {
      items.value = listResult.value || []
      if (selectedId.value && !items.value.some((item) => keyOf(item) === String(selectedId.value))) selectedId.value = null
      if (!selectedId.value && items.value.length) selectedId.value = items.value[0].notificationId
    } else {
      throw listResult.reason
    }
    if (countsResult.status === 'fulfilled' && countsResult.value) counts.value = countsResult.value
    else if (countsResult.status === 'rejected') error.value = '通知计数加载失败，请重试'
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : '通知加载失败，请重试'
  } finally {
    loading.value = false
    refreshing.value = false
  }
}
async function refresh() { await load(filter.value, true) }
async function selectItem(item: NotificationItem) {
  selectedId.value = item.notificationId
  if (item.readAt) return
  try {
    await notificationsApi.markRead(item.notificationId)
    item.readAt = new Date().toISOString()
    counts.value = { ...counts.value, unread: Math.max(0, counts.value.unread - 1) }
  } catch {
    // Marking read is best effort; the item remains selectable and can be retried.
  }
}
async function resolve(item: NotificationItem, action: 'accept' | 'reject') {
  if (!isPending(item) || busyKey.value) return
  if (action === 'reject' && !window.confirm('确定拒绝这条好友申请吗？')) return
  const key = keyOf(item)
  busyKey.value = `${action}:${key}`
  actionErrors.value = { ...actionErrors.value, [key]: '' }
  try {
    if (action === 'accept') await notificationsApi.accept(item.friendRequestId)
    else await notificationsApi.reject(item.friendRequestId)
    item.requestStatus = action === 'accept' ? 'ACCEPTED' : 'REJECTED'
    item.handledAt = new Date().toISOString()
    counts.value = { ...counts.value, unhandled: Math.max(0, counts.value.unhandled - 1) }
    showToast(action === 'accept' ? '已接受好友申请' : '已拒绝好友申请')
  } catch (cause) {
    actionErrors.value = { ...actionErrors.value, [key]: actionMessage(cause) }
  } finally {
    busyKey.value = null
  }
}
watch(filter, (value) => { void load(value) })
onMounted(() => { void load() })
</script>

<template>
  <section class="friend-request-inbox" aria-label="好友申请收件箱">
    <header class="friend-request-inbox__header">
      <div>
        <div class="friend-request-inbox__eyebrow">INBOX CANVAS</div>
        <h1>好友申请</h1>
        <p>查看并处理想和你一起出发的人。</p>
      </div>
      <div class="friend-request-inbox__actions">
        <span class="friend-request-inbox__count" aria-live="polite">未读 {{ counts.unread }} · 待处理 {{ counts.unhandled }}</span>
        <button class="friend-request-inbox__refresh" type="button" :disabled="refreshing" @click="refresh">{{ refreshing ? '刷新中' : '刷新' }}</button>
      </div>
    </header>

    <div class="friend-request-inbox__filters" role="tablist" aria-label="通知筛选">
      <button type="button" role="tab" :aria-selected="filter === 'PENDING'" :class="{ active: filter === 'PENDING' }" @click="filter = 'PENDING'">待处理 <b>{{ counts.unhandled }}</b></button>
      <button type="button" role="tab" :aria-selected="filter === 'ALL'" :class="{ active: filter === 'ALL' }" @click="filter = 'ALL'">全部</button>
    </div>

    <div class="friend-request-inbox__body">
      <aside class="friend-request-inbox__list" aria-label="好友申请列表">
        <div v-if="loading && !hasList" class="friend-request-inbox__skeleton" aria-label="正在加载"><span v-for="n in 4" :key="n"></span></div>
        <div v-else-if="!hasList && !error" class="friend-request-inbox__empty"><strong>{{ filter === 'PENDING' ? '暂时没有待处理申请' : '还没有通知' }}</strong><span>新的好友申请会显示在这里。</span></div>
        <div v-else-if="error && !hasList" class="friend-request-inbox__error-panel" role="alert"><strong>通知加载失败</strong><span>{{ error }}</span><button type="button" @click="refresh">重试</button></div>
        <template v-else>
          <p v-if="error" class="friend-request-inbox__inline-error" role="alert">{{ error }} <button type="button" @click="refresh">重试</button></p>
          <button v-for="item in items" :key="keyOf(item)" type="button" class="friend-request-card" :class="{ active: selected && keyOf(selected) === keyOf(item), unread: !item.readAt }" @click="selectItem(item)">
            <span class="friend-request-card__avatar"><img v-if="item.avatarUrl" :src="item.avatarUrl" :alt="`${displayName(item)}头像`" /><span v-else>{{ initials(item) }}</span></span>
            <span class="friend-request-card__copy"><strong>{{ displayName(item) }}</strong><small>@{{ item.username }}</small><span>请求添加你为好友 · {{ relativeTime(item.createdAt) }}</span><small v-if="actionErrors[keyOf(item)]" class="friend-request-card__error" role="alert">操作失败，请重试</small></span>
            <span class="friend-request-card__status" :class="`is-${statusLabel(item) === '待处理' ? 'pending' : 'done'}`">{{ statusLabel(item) }}</span>
          </button>
        </template>
      </aside>

      <article v-if="selected" class="friend-request-inbox__detail" aria-label="好友申请详情">
        <div class="friend-request-detail__identity"><span class="friend-request-card__avatar friend-request-card__avatar--large"><img v-if="selected.avatarUrl" :src="selected.avatarUrl" :alt="`${displayName(selected)}头像`" /><span v-else>{{ initials(selected) }}</span></span><div><span class="friend-request-inbox__eyebrow">好友申请</span><h2>{{ displayName(selected) }}</h2><p>@{{ selected.username }} · {{ relativeTime(selected.createdAt) }}</p></div><span class="friend-request-card__status" :class="`is-${selectedIsPending ? 'pending' : 'done'}`">{{ statusLabel(selected) }}</span></div>
        <div class="friend-request-detail__message"><strong>{{ displayName(selected) }} 请求添加你为好友</strong><p>成为好友后，你们可以一起邀请参加旅程并分享行程动态。</p></div>
        <p v-if="actionErrors[keyOf(selected)]" class="friend-request-detail__error" role="alert">{{ actionErrors[keyOf(selected)] }}</p>
        <div v-if="selectedIsPending" class="friend-request-detail__actions"><button type="button" class="friend-request-detail__accept" :disabled="!!busyKey" @click="resolve(selected, 'accept')">{{ busyKey === `accept:${keyOf(selected)}` ? '接受中…' : '接受' }}</button><button type="button" class="friend-request-detail__reject" :disabled="!!busyKey" @click="resolve(selected, 'reject')">{{ busyKey === `reject:${keyOf(selected)}` ? '拒绝中…' : '拒绝' }}</button></div>
        <p v-else class="friend-request-detail__handled">这条申请已处理，记录仍保留在通知中。</p>
      </article>
      <article v-else class="friend-request-inbox__detail friend-request-inbox__detail--placeholder"><strong>选择一条申请</strong><span>在左侧列表中查看详情。</span></article>
    </div>
    <div v-if="toast" class="friend-request-inbox__toast" role="status">{{ toast }}</div>
  </section>
</template>
