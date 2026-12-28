<script setup lang="ts">
// 本地图标随页面打包，断网时也能显示。
const paths = {
  brand: 'M9 2h6v7h7v6h-7v7H9v-7H2V9h7z',
  person: 'M16 7a4 4 0 1 1-8 0 4 4 0 1 1 8 0M4 21v-2a6 6 0 0 1 6-6h4a6 6 0 0 1 6 6v2',
  file: 'M6 3h12a2 2 0 0 1 2 2v16H4V5a2 2 0 0 1 2-2M8 8h8M8 12h8M8 16h4',
  pulse: 'M2 12h5l3-9 4 18 3-9h5',
  history: 'M3 5v5h5M3 10a9 9 0 1 1 1 7M12 7v6l4 2',
  assist: 'M10 3Q11 12 19 13Q11 14 10 22Q9 14 1 13Q9 12 10 3ZM19 2v6m-3-3h6',
  check: 'M12 2l9 4v6q0 6-9 10-9-4-9-10V6zM8 12l3 3 5-6',
  flow: 'M3 3h7v6H3zM14 15h7v6h-7zM6 9v9h8M14 5h7m-3-3 3 3-3 3'
}
defineProps<{ name: keyof typeof paths }>()
</script>
<template>
  <svg width="20" height="20" viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" stroke-linecap="round"><path :d="paths[name]"/></svg>
</template>
