<script setup lang="ts">
import type { WorkbenchNavKey } from '../../types/workbench'
defineProps<{ activeKey: WorkbenchNavKey; user: { name: string; email: string; initial: string } }>()
const labels: Record<WorkbenchNavKey, string> = { home: '首页', friends: '好友', joined: '参与活动', created: '发起活动', messages: '消息', settings: '设置' }
function openMessages() { window.location.hash = '#/messages' }
</script>
<template><header class="workbench-topbar"><div class="workbench-crumb">工作台 <span>/</span> <strong>{{ labels[activeKey] }}</strong></div><div class="workbench-topbar__actions"><button class="workbench-icon-button" type="button" aria-label="消息提醒" @click="openMessages">♧<i /></button><div class="workbench-user"><span class="avatar avatar--ink">{{ user.initial }}</span><div><strong>{{ user.name }}</strong><span>{{ user.email }}</span></div></div></div></header></template>
