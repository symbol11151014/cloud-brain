<script setup lang="ts">
import {computed,ref,watch} from 'vue'
import GraphPanel from './GraphPanel.vue'
import type {Match} from '../api/rx'
const props=defineProps<{diagnosis:string;items:Match[];excluded:Match[]}>()
const recommended=computed(()=>props.items.filter(item=>item.reason!=='医生添加'))
const rows=computed(()=>[...recommended.value.map(item=>({item,blocked:false})),...props.excluded.map(item=>({item,blocked:true}))])
const index=ref(0)
watch(rows,()=>index.value=0)
const row=computed(()=>rows.value[index.value]??rows.value[0])
const paths=computed(()=>row.value?.item.paths?.filter(p=>p.risk!=='UNKNOWN')??[])
const ingredients=computed(()=>[...new Set(paths.value.filter(p=>p.reason==='成分关系').map(p=>p.nodes[1]).filter(Boolean))])
const allergy=computed(()=>paths.value.find(p=>p.nodes.includes('过敏史')))
const sources=computed(()=>[...new Set(paths.value.map(p=>p.source).filter(Boolean))])
</script>
<template>
<GraphPanel v-if="row" class="retrieval" label="调整推荐依据高度">
  <header><h2>推荐依据</h2><span>AI 推荐 {{recommended.length}} 种</span><span v-if="excluded.length" class="red">过敏关联 {{excluded.length}} 种</span></header>
  <nav aria-label="选择药品查看检索路径">
    <button v-for="(r,i) in rows" :key="r.item.drug.drugId" :aria-pressed="row===r" :class="{red:r.blocked}" @click="index=i">{{r.blocked?'未推荐 · ':''}}{{r.item.drug.name}}</button>
  </nav>
  <div :key="row.item.drug.drugId" class="chain" :class="{red:row.blocked}" aria-live="polite">
    <b>{{diagnosis}}</b><small>检索 →</small><b>{{row.item.drug.name}}</b>
    <template v-if="ingredients.length || allergy"><small>含有 →</small><b>{{ingredients.join('、')||allergy?.nodes[1]}}</b></template>
    <template v-if="allergy"><small>关联 →</small><b>过敏史 · {{allergy.nodes.at(-2)}}</b></template>
  </div>
  <details v-if="row.blocked ? sources.length : paths.length" :key="'source'+row.item.drug.drugId"><summary>{{row.blocked?'查看资料来源':'查看药品资料'}}</summary>
    <template v-if="!row.blocked">
      <div v-for="p in paths.filter(p=>p.reason!=='成分关系')" :key="p.reason">{{p.reason}}</div>
    </template>
    <small v-if="sources.length">{{row.blocked?'':'资料来源　'}}{{sources.join('、')}}</small>
  </details>
</GraphPanel>
</template>
<style scoped>
.retrieval header,nav,.chain{display:flex;align-items:center;gap:8px 14px;flex-wrap:wrap}
.retrieval header{color:var(--rx-action);font-size:14px}
.retrieval h2{border:0;margin:0;padding:0}
nav{margin:8px 0}
nav button{font-size:14px;padding:4px 10px}
nav button[aria-pressed=true]{background:var(--rx-selected);border-color:currentColor;box-shadow:inset 0 -2px currentColor}
.chain{color:var(--rx-strong);font-size:15px}
.chain small{font-size:13px}
.retrieval .red{color:#ad322b}
nav button.red[aria-pressed=true]{background:#fff2ef}
details{margin-top:6px;font-size:14px;color:var(--rx-copy)}
summary{cursor:pointer;color:var(--rx-action)}
@media(prefers-reduced-motion:no-preference){.chain b{animation:enter .23s backwards}.chain b:nth-of-type(2){animation-delay:.1s}.chain b:nth-of-type(3){animation-delay:.2s}.chain b:nth-of-type(4){animation-delay:.3s}}
@keyframes enter{from{opacity:0;transform:translateX(-6px)}}
</style>
