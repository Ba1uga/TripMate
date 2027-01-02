<script setup lang="ts">
import { computed, ref } from 'vue'
import type { GroupDetail, GroupMember } from '../../types/group'
import DetailSummaryHeader from './DetailSummaryHeader.vue'
import FriendInviteDrawer from './FriendInviteDrawer.vue'
import PreferenceWorkspace from './PreferenceWorkspace.vue'

const props = defineProps<{
  detail: GroupDetail
  currentUserId: number | null
  ownerName?: string | null
  canManage?: boolean
  preferenceSensitiveVisible?: boolean
}>()
const emit = defineEmits<{
  back: []
  edit: []
  toast: [message: string]
}>()

const inviteOpen = ref(false)
const isOwner = computed(() => props.detail.status === 'ACTIVE' && (props.canManage ?? props.detail.members.some((member) => member.userId === props.currentUserId && member.role === 'OWNER')))
const canInvite = computed(() => props.detail.status === 'ACTIVE' && (props.canManage ?? props.detail.members.some((member) => member.userId === props.currentUserId && (member.role === 'OWNER' || member.role === 'MEMBER'))))

function memberLabel(member: GroupMember) {
  return member.nickname || member.username || '成员'
}
</script>

<template>
  <section class="activity-detail" :data-group-id="detail.id">
    <DetailSummaryHeader
      :detail="detail"
      :is-owner="isOwner"
      :can-invite="canInvite"
      :back-label="canManage ? '返回我的活动' : '返回参与活动'"
      @back="emit('back')"
      @invite="inviteOpen = true"
      @edit="emit('edit')"
    />
    <div v-if="detail.status === 'DISSOLVED'" class="activity-detail__readonly" role="note">
      <strong>历史活动 · 只读</strong><span>活动已解散，以下内容仅供查看。</span>
    </div>

    <nav class="activity-detail__nav" aria-label="活动内容">
      <a href="#activity-preferences">个人偏好</a>
      <a href="#activity-discussion">讨论</a>
      <a href="#activity-deliberation">协商</a>
      <a href="#activity-plan">当天计划</a>
      <a href="#activity-demand">公共需求</a>
      <a href="#activity-members">成员</a>
    </nav>
    <div class="activity-detail__columns">
      <main class="activity-detail__main">
        <section id="activity-preferences" class="activity-detail__module" aria-label="成员个人偏好">
          <PreferenceWorkspace
            :group-id="detail.id"
            :current-user-id="currentUserId"
            :status="detail.status"
            :members="detail.members"
            :readonly="detail.status !== 'ACTIVE'"
            :sensitive-visible="preferenceSensitiveVisible"
          />
        </section>
        <section id="activity-discussion" class="activity-detail__module" aria-label="活动讨论"><slot name="discussion" /></section>
        <section id="activity-deliberation" class="activity-detail__module" aria-label="活动协商"><slot name="deliberation" /></section>
      </main>
      <aside class="activity-detail__side">
        <section id="activity-plan" class="activity-detail__module" aria-label="当天计划"><slot name="plan" /></section>
        <section id="activity-demand" class="activity-detail__module" aria-label="公共需求"><slot name="demand" /></section>
        <section id="activity-members" class="activity-detail__module" aria-label="同行成员">
          <h3>同行成员</h3>
          <ul class="activity-detail__members">
            <li v-for="member in detail.members" :key="member.userId">
              <img v-if="member.avatarUrl" :src="member.avatarUrl" :alt="`${memberLabel(member)}头像`">
              <span v-else class="activity-detail__avatar">{{ memberLabel(member)[0] }}</span>
              <span><strong>{{ memberLabel(member) }}</strong><small>{{ member.role === 'OWNER' ? '发起人' : '成员' }}</small></span>
            </li>
          </ul>
        </section>
      </aside>
    </div>
    <FriendInviteDrawer
      :group-id="detail.id"
      :members="detail.members"
      :open="inviteOpen && canInvite"
      @close="inviteOpen = false"
      @toast="emit('toast', $event)"
    />
  </section>
</template>

<style scoped>
.activity-detail { --created-line:#e2e9e3; --created-muted:#74817b; --created-ink:#263b36; --created-green:#4d795f; --created-green-soft:#e8f0e8; --created-paper:#f7f9f5; --created-orange:#cd744e; --created-orange-dark:#ae5b3d; color:var(--created-ink); }
.activity-detail__nav { display:flex; gap:18px; overflow:auto; margin-top:20px; padding:10px 0; border-bottom:1px solid var(--created-line); }
.activity-detail__nav a { flex:none; color:var(--created-muted); font-size:11px; text-decoration:none; }
.activity-detail__nav a:hover { color:var(--created-ink); }
.activity-detail__columns { display:grid; grid-template-columns:minmax(0,1.15fr) minmax(280px,.85fr); gap:24px; align-items:start; margin-top:18px; }
.activity-detail__main,.activity-detail__side { display:grid; gap:20px; min-width:0; }
.activity-detail__module { min-width:0; border-top:1px solid var(--created-line); padding-top:16px; scroll-margin-top:16px; }
.activity-detail__module h3 { margin:0 0 12px; font-size:14px; }
.activity-detail__members { display:grid; gap:8px; margin:0; padding:0; list-style:none; }
.activity-detail__members li { display:flex; align-items:center; gap:10px; font-size:12px; }
.activity-detail__members li > span:last-child { display:grid; gap:3px; }
.activity-detail__members img,.activity-detail__avatar { display:grid; place-items:center; width:32px; height:32px; border:0; border-radius:50%; object-fit:cover; background:var(--created-green-soft); color:var(--created-green); font-size:12px; font-weight:700; }
.activity-detail__members small { color:var(--created-muted); font-size:10px; }
.activity-detail__readonly { display:flex; gap:10px; margin-top:18px; padding:12px 14px; border-left:3px solid #8b8175; background:#f0efeb; color:#514e48; font-size:12px; }
.activity-detail__readonly span { color:#6e6a63; }
@media (max-width:760px) { .activity-detail__columns { grid-template-columns:1fr; } }
</style>
