<script setup lang="ts">
// 公共页头：品牌标识 + 系统名与功能名，右侧用户信息与操作区（视觉规范 2026-12-28）。
defineProps<{ title: string; userName?: string }>()
</script>

<template>
  <header>
    <div class="line">
      <div class="brand"><span aria-hidden="true">医</span></div>
      <div class="title-block">
        <small>云脑医疗</small>
        <h1>{{ title }}</h1>
      </div>
    </div>
    <div class="line header-actions">
      <small v-if="userName">{{ userName }}</small>
      <slot name="actions" />
    </div>
  </header>
</template>

<style scoped src="../views/workspace.css"></style>
