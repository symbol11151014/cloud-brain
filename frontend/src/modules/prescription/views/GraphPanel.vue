<script setup lang="ts">
import {ref} from 'vue'
defineProps<{label:string}>()
const height=ref<number>()
let drag:{id:number;y:number;height:number}|undefined
function start(e:PointerEvent){
  if(e.button!==0)return
  const el=e.currentTarget as HTMLElement
  el.setPointerCapture(e.pointerId)
  drag={id:e.pointerId,y:e.clientY,height:el.parentElement!.offsetHeight}
}
function resize(h:number){height.value=Math.max(96,Math.min(innerHeight*.64,h))}
function move(e:PointerEvent){
  if(drag?.id===e.pointerId)resize(drag.height+drag.y-e.clientY)
}
</script>
<template>
<section class="card before-graph adjustable" :style="{'--panel-limit':height?'64vh':undefined,height:height?height+'px':undefined}">
  <div class="grip" role="separator" :aria-label="label" title="上下拖动调整高度，双击恢复默认高度" tabindex="0" aria-orientation="horizontal"
    @pointerdown.prevent="start" @pointermove="move" @lostpointercapture="drag=undefined"
    @keydown.up.prevent="resize(($event.currentTarget as HTMLElement).parentElement!.offsetHeight+24)"
    @keydown.down.prevent="resize(($event.currentTarget as HTMLElement).parentElement!.offsetHeight-24)"
    @keydown.home.prevent="height=undefined" @dblclick="height=undefined"></div>
  <div class="scroll">
    <slot/>
  </div>
</section>
</template>
<style scoped>
.rx48 .before-graph.adjustable{position:relative;overflow:visible;padding:0;max-height:var(--panel-limit,25vh);min-height:96px;display:flex;flex-direction:column}
.retrieval{--panel-limit:64vh}
.scroll{flex:1 1 auto;padding:13px 18px;overflow:auto;min-height:0}
.grip{position:absolute;inset:-7px 0 auto;height:15px;display:grid;place-items:center;cursor:ns-resize;touch-action:none;z-index:2}
.grip:after{content:'';width:64px;height:5px;border-radius:5px;background:var(--rx-grip)}
.grip:hover:after,.grip:active:after,.grip:focus-visible:after{background:var(--rx-brand)}
</style>
