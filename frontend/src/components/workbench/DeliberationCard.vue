<script setup lang="ts">
import { computed, ref } from 'vue'
export type DeliberationCardState = 'loading' | 'empty' | 'error' | 'ready'
const props = defineProps<{ state?: DeliberationCardState; topic?: string; status?: string; error?: string }>()
const emit = defineEmits<{ retry: [] }>()
const localState = ref<DeliberationCardState>(props.state || 'empty')
const state = computed(() => props.state || localState.value)
</script>
<template>
  <section class="deliberation-card" data-testid="deliberation-card">
    <p v-if="state === 'loading'">正在加载协商状态…</p>
    <p v-else-if="state === 'empty'">尚未发起协商</p>
    <div v-else-if="state === 'error'" role="alert"><p>{{ error || '协商状态加载失败' }}</p><button type="button" @click="emit('retry')">重试</button></div>
    <div v-else><strong>{{ topic || '协商话题' }}</strong><span>{{ status || 'OPEN' }}</span></div>
  </section>
</template>
