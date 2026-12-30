<script setup lang="ts">
import type { InputHTMLAttributes } from 'vue'
withDefaults(defineProps<{
  modelValue: string
  id: string
  label: string
  placeholder: string
  autocomplete?: string
  icon?: 'mail' | 'lock' | 'user'
  type?: string
  eyeKey?: string
  visible?: boolean
  inputmode?: InputHTMLAttributes['inputmode']
  maxlength?: number
  minlength?: number
  required?: boolean
}>(), {
  autocomplete: 'off',
  icon: 'mail',
  type: 'text',
  eyeKey: undefined,
  visible: false,
  inputmode: undefined,
  maxlength: undefined,
  minlength: undefined,
  required: false,
})

const emit = defineEmits<{
  'update:modelValue': [value: string]
  input: []
  toggle: []
}>()

function handleInput(event: Event) {
  emit('update:modelValue', (event.target as HTMLInputElement).value)
  emit('input')
}
</script>

<template>
  <label class="field">
    <svg v-if="icon === 'mail'" viewBox="0 0 24 24" aria-hidden="true">
      <rect x="3" y="5" width="18" height="14" rx="2" />
      <path d="m4 7 8 6 8-6" />
    </svg>
    <svg v-else-if="icon === 'lock'" viewBox="0 0 24 24" aria-hidden="true">
      <rect x="4" y="10" width="16" height="11" rx="2" />
      <path d="M8 10V7a4 4 0 0 1 8 0v3m-4 5v2" />
    </svg>
    <svg v-else viewBox="0 0 24 24" aria-hidden="true">
      <circle cx="12" cy="8" r="4" />
      <path d="M4 20c1-4 4-6 8-6s7 2 8 6" />
    </svg>
    <input
      :id="id"
      :value="modelValue"
      :type="eyeKey ? (visible ? 'text' : 'password') : type"
      :autocomplete="autocomplete"
      :placeholder="placeholder"
      :aria-label="label"
      :inputmode="inputmode"
      :maxlength="maxlength"
      :minlength="minlength"
      :required="required"
      @input="handleInput"
    />
    <button
      v-if="eyeKey"
      class="eye"
      type="button"
      :data-eye="eyeKey"
      :aria-label="visible ? '隐藏密码' : '显示密码'"
      @click="emit('toggle')"
    >{{ visible ? '隐藏' : '显示' }}</button>
  </label>
</template>
