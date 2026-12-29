<script setup lang="ts">
defineProps<{ message: string }>()
</script>
<template><div class="workbench-toast" :class="{ 'is-visible': message }" role="status" aria-live="polite">{{ message }}</div></template>