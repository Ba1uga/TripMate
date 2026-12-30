<script setup lang="ts">
import type { MemberSummary } from '../../types/workbench'
defineProps<{ members: MemberSummary[] }>()
</script>
<template><article class="workbench-panel"><div class="panel-heading"><h3>同行者</h3><button type="button" class="text-button">查看成员 →</button></div><div class="member-list"><div v-for="member in members" :key="member.id" class="member-row"><span class="avatar" :class="`avatar--${member.tone}`">{{ member.initial }}</span><div><strong>{{ member.name }}</strong><span>{{ member.role }} · {{ member.detail }}</span></div><b :class="member.state === '已完成' ? 'member-state--done' : 'member-state--progress'">{{ member.state }}</b></div></div></article></template>