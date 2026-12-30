<script setup lang="ts">
import type { ActivityLogItem } from '../../types/workbench'
defineProps<{ items: ActivityLogItem[] }>()
</script>
<template><article class="workbench-panel"><div class="panel-heading"><h3>最近发生</h3><button type="button" class="text-button">活动动态 →</button></div><div class="activity-list"><div v-for="item in items" :key="item.id" class="activity-row"><i :class="`activity-dot--${item.tone}`" /><div><strong>{{ item.title }}</strong><span>{{ item.detail }}</span></div><small>{{ item.time }}</small></div></div></article></template>