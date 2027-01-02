<script setup lang="ts">
import { computed } from 'vue'
import { displayCity, displayDate } from '../../composables/useGroups'
import { DEFAULT_AVATAR_LIMIT, memberAvatars } from '../../domain/memberAvatars'
import type { GroupDetail, GroupMember } from '../../types/group'

const props = withDefaults(defineProps<{ detail: GroupDetail; isOwner: boolean; canInvite: boolean; backLabel?: string }>(), { backLabel: '返回我的活动' })
const emit = defineEmits<{ back: []; invite: []; edit: [] }>()

const avatars = computed(() => memberAvatars(props.detail.members, DEFAULT_AVATAR_LIMIT))
const statusLabel = computed(() => (props.detail.status === 'DISSOLVED' ? '已解散' : '共建中'))

function initial(member: GroupMember): string {
  return (member.nickname || member.username || '?')[0] || '?'
}
</script>

<template>
  <div class="summary">
    <button class="summary__back" type="button" @click="emit('back')">← {{ props.backLabel }}</button>
    <div class="summary__head">
      <div class="summary__main">
        <div class="summary__eyebrow">YOUR NEXT JOURNEY</div>
        <h2 class="summary__name">{{ detail.name }}</h2>
        <div class="summary__meta">
          <span class="summary__status" :class="{ 'is-dissolved': detail.status === 'DISSOLVED' }">{{ statusLabel }}</span>
          <span class="summary__citydate">{{ displayCity(detail.targetCity) }} · {{ displayDate(detail.travelDate) }}</span>
        </div>
      </div>
      <div class="summary__side">
        <div class="summary__avatars" :aria-label="`${detail.members.length} 位同行者`">
          <span v-for="member in avatars.shown" :key="member.userId" class="summary__avatar" :title="member.nickname || member.username">{{ initial(member) }}</span>
          <span v-if="avatars.overflow" class="summary__avatar summary__avatar--more" :title="`另有 ${avatars.overflow} 人`">+{{ avatars.overflow }}</span>
        </div>
        <div class="summary__actions">
          <button v-if="canInvite" class="summary__button summary__button--primary" type="button" @click="emit('invite')"><span class="summary__plus">＋</span>邀请好友</button>
          <button v-if="isOwner && detail.status === 'ACTIVE'" class="summary__button summary__button--ghost" type="button" @click="emit('edit')">编辑资料</button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.summary { margin-top: 28px; }
.summary__back { display: inline-flex; align-items: center; gap: 8px; margin-bottom: 20px; border: 0; background: transparent; color: var(--created-muted); font-size: 12px; font-weight: 500; cursor: pointer; }
.summary__head { display: flex; align-items: flex-start; justify-content: space-between; gap: 24px; flex-wrap: wrap; }
.summary__eyebrow { margin-bottom: 12px; color: var(--created-orange-dark); font-size: 10px; font-weight: 700; letter-spacing: .11em; }
.summary__name { margin: 0 0 10px; font-family: Georgia, 'Noto Serif SC', serif; font-size: clamp(24px, 3vw, 30px); font-weight: 600; letter-spacing: -.03em; }
.summary__meta { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.summary__status { padding: 5px 9px; border-radius: 4px; background: var(--created-green-soft); color: oklch(45% .06 145); font-size: 10px; white-space: nowrap; }
.summary__status.is-dissolved { background: oklch(93% .02 30); color: oklch(48% .03 30); }
.summary__citydate { color: var(--created-muted); font-size: 12px; }
.summary__side { display: flex; flex-direction: column; align-items: flex-end; gap: 12px; }
.summary__avatars { display: flex; align-items: center; }
.summary__avatar { display: grid; place-items: center; width: 30px; height: 30px; margin-left: -6px; border: 2px solid var(--created-paper); border-radius: 50%; background: var(--created-ink); color: oklch(99% .01 78); font-size: 11px; font-weight: 800; }
.summary__avatar:first-child { margin-left: 0; }
.summary__avatar--more { background: var(--created-muted); }
.summary__actions { display: flex; align-items: center; gap: 8px; }
.summary__button { display: inline-flex; align-items: center; justify-content: center; gap: 7px; min-height: 38px; border: 1px solid transparent; border-radius: 6px; padding: 0 15px; font: 600 12px/1 'Noto Sans SC', sans-serif; cursor: pointer; transition: transform .18s ease, background .18s ease; }
.summary__button:hover:not(:disabled) { transform: translateY(-1px); }
.summary__button--primary { background: var(--created-orange); color: oklch(99% .01 78); }
.summary__button--primary:hover:not(:disabled) { background: var(--created-orange-dark); }
.summary__button--ghost { background: transparent; border-color: var(--created-line); color: var(--created-muted); }
.summary__plus { font-size: 15px; line-height: 0; }
@media (max-width: 620px) { .summary__head { flex-direction: column; align-items: stretch; } .summary__side { align-items: flex-start; } }
</style>
