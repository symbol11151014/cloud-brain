<script setup lang="ts">
import { inject, ref } from 'vue'
import Icon from '../components/ClinicalIcon.vue'

const online = inject('t43-mode') === 'deepseek'
const id = String(Date.now())
const pending = ref(false)
const error = ref('')
const path = '/record?encounterId=' + id

// 仅初始化本机测试替身，不创建真实挂号或处方。失败时留在本页供用户重试。
async function start() {
  if (pending.value) return
  pending.value = true
  error.value = ''
  try {
    const res = await fetch('/record-demo/' + id + '/CONFIRMED', {
      method:'POST', signal:AbortSignal.timeout(8000)
    })
    if (!res.ok || !(await res.text()).endsWith('已设置 CONFIRMED')) throw new Error()
    location.assign(path)
  } catch {
    error.value = '示例就诊准备失败。请检查演示窗口是否已关闭，然后刷新页面重试。'
    pending.value = false
  }
}
</script>
<template>
  <main>
    <header><Icon name="brand"/>云脑医院<span>门诊病历助手</span><small>{{ online ? 'DeepSeek 在线模式' : '离线演示' }}</small></header>
    <article>
      <div class="intro">
        <b>医生工作台　 /　 模拟接诊</b>
        <h1>为复诊患者写一份病历</h1>
        <p>你是本次接诊医生。患者已挂号，诊断和处方已备好。<br>点击下方按钮，跟着页面提示完成病历和归档。</p>
        <a id="go" :href="path" @click.prevent="start" :aria-disabled="pending">{{ pending ? '正在准备就诊…' : '开始写病历　→' }}</a>
        <p class="hint">每次开始都会新建一次虚构就诊，之前的病历会保留。</p>
        <p v-if="error" role="alert">{{ error }}</p>
      </div>
      <div class="sheet">
        <div class="case"><Icon name="person"/>示例患者 <strong>复诊</strong></div>
        <dl><dt>主诉</dt><dd>间断咳嗽 3 天</dd><dt>体温</dt><dd>36.6 ℃</dd><dt>诊断与处方</dt><dd>已确认</dd></dl>
        <svg viewBox="0 0 300 52" aria-hidden="true"><path d="M0 29h45l8-9 9 9h24l9-25 10 44 12-27 7 8h46l9-9 9 9h23l9-25 10 44 12-27 7 8h51" fill="none" stroke="currentColor" stroke-width="2.4"/></svg>
      </div>
    </article>
    <ol>
      <li><Icon name="flow"/><div><b>1　填写资料</b><p>执行复诊流程，填入示例。</p></div></li>
      <li><Icon name="assist"/><div><b>2　核对病历</b><p>生成记录，核对后采纳并保存。</p></div></li>
      <li><Icon name="check"/><div><b>3　完成就诊</b><p>质检、确认归档，再完成就诊。</p></div></li>
    </ol>
    <footer>{{ online ? '模型调用会将相关内容发送给 DeepSeek，可能产生费用。仅限虚构资料。' : '本机教学演示，使用模拟模型和虚构资料。无需登录，也无需其他小组启动服务。' }}</footer>
  </main>
</template>
<style scoped>
main{background:linear-gradient(150deg,#eff7fa,#f4f8fc);min-height:100vh;box-sizing:border-box;padding:0 max(5%,calc(50% - 540px)) 32px;color:#153650;font:16px/1.75 "Microsoft YaHei",sans-serif}
header,.case,li{display:flex;gap:12px;align-items:center}
header{font-size:22px;font-weight:bold;padding:28px 0 42px;flex-wrap:wrap}
header span{font-size:16px;border-left:1px solid #bdcfdf;padding-left:14px;font-weight:400}
small,strong{margin-left:auto;border-radius:20px;padding:4px 14px;font-size:13px;background:#dbf4ed;color:#07675a}
article{display:grid;grid-template-columns:1.5fr 1fr;gap:36px;background:linear-gradient(115deg,#133953,#095f70 72%,#168882);color:white;padding:clamp(24px,5vw,60px);border-radius:22px;align-items:center;box-shadow:0 18px 45px #0c486014}
.intro b{color:#9fe8dc;font-size:14px}
h1{font-size:clamp(26px,3.3vw,40px);line-height:1.4;margin:16px 0}
p{margin:4px 0;color:#e2f1f7}
a{display:inline-block;text-decoration:none;color:#075453;background:#fff;padding:13px 32px;font-weight:700;border-radius:9px;margin:28px 0 10px;font-size:18px}
a:hover,a:focus-visible{background:#c7fff2}
.hint{font-size:13px;color:#cde5ec}
.sheet{background:white;padding:26px 28px 12px;color:#143951;border-radius:15px}
.case{font-weight:bold;border-bottom:1px solid #dce9f0;padding-bottom:14px}
dl{display:grid;grid-template-columns:auto auto;gap:12px;font-size:15px}
dt{color:#567084}dd{text-align:right;margin:0;font-weight:600}
svg{color:#07867e;flex:none}
header svg,li svg{width:28px;height:28px}
.sheet>svg{width:100%}
ol{display:grid;grid-template-columns:repeat(3,1fr);gap:14px;margin:24px 0;padding:0}
li{background:white;padding:22px;border:1px solid #dce8f0;border-radius:14px;align-items:flex-start}
li p,footer{color:#516d82;font-size:14px}
footer{text-align:center}
@media(max-width:850px){article,ol{grid-template-columns:1fr}article{gap:20px}header{padding:18px 0}li{padding:14px}.sheet>svg{display:none}.sheet{padding:16px}.intro p{font-size:14px}}
</style>
