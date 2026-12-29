<script setup lang="ts">
import type { WorkbenchNavItem, WorkbenchNavKey } from '../../types/workbench'
defineProps<{ items: WorkbenchNavItem[]; activeKey: WorkbenchNavKey }>()
const emit = defineEmits<{ select: [key: WorkbenchNavKey] }>()
const icons: Record<WorkbenchNavKey, string> = { home: '⌂', friends: '◎', joined: '▣', created: '↗', messages: '◌', settings: '⚙' }
</script>
<template><aside class="workbench-sidebar" aria-label="主导航"><div class="workbench-brand"><img src="/assets/tripmate-logo.png" alt="TripMate" /></div><nav class="workbench-nav"><button v-for="item in items" :key="item.key" class="workbench-nav__item" :class="{ 'is-active': item.key === activeKey }" type="button" :aria-label="item.label" :aria-current="item.key === activeKey ? 'page' : undefined" @click="emit('select', item.key)"><span aria-hidden="true">{{ icons[item.key] }}</span><b v-if="item.unread" class="workbench-nav__badge">{{ item.unread }}</b></button></nav><div class="workbench-sidebar__mark">GO TOGETHER</div></aside></template>