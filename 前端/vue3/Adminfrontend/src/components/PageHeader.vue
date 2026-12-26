<script setup>
defineProps({
  title: { type: String, default: '' },
  subtitle: { type: String, default: '' },
})
</script>

<template>
  <div class="admin-page-header">
    <div>
      <h2 class="admin-page-header__title">
        <slot name="title">{{ title }}</slot>
      </h2>
      <div v-if="subtitle || $slots.subtitle" class="admin-page-header__subtitle">
        <slot name="subtitle">{{ subtitle }}</slot>
      </div>
    </div>
    <div v-if="$slots.default" class="admin-page-header__actions">
      <slot />
    </div>
  </div>
</template>
