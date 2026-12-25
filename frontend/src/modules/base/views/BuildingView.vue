<script setup lang="ts">
// 建设中占位页：未上线的功能入口统一落在这里，待对应页面合并后替换链接。
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()

const from = computed(() =>
  typeof route.query.from === 'string' && route.query.from ? route.query.from : '该页面')
</script>

<template>
  <main class="base">
    <section class="blank">
      <h1>{{ from }}正在建设中</h1>
      <p>功能即将上线，敬请期待。</p>
      <button class="primary" @click="router.back()">返 回</button>
    </section>
  </main>
</template>

<style scoped src="./workspace.css"></style>
