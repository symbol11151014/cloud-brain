<template>
  <main>
    <small>东软云医院　/　开发环境</small>
    <h1>云脑诊疗</h1>
    <p>前端骨架已启动。各组可在自己的 routes.ts 中注册页面。</p>
    <ol>
      <li>AI 导诊　 ·　triage</li>
      <li>处方助手　·　prescription</li>
      <li>病历助手　·　record</li>
    </ol>
    <p>第一组 · AI 导诊页面入口：</p>
    <ul>
      <li><RouterLink to="/triage/chat">AI 智能导诊（聊天）</RouterLink></li>
      <li><RouterLink to="/triage/booking">智能推荐与在线挂号</RouterLink></li>
    </ul>
  </main>
</template>

<style scoped>
main { max-width: 42rem; margin: 14vh auto; padding: 1.5rem; color: #143451; font: 1rem/1.7 system-ui; }
small { color: #007569; font-weight: 600; }
h1 { margin: 1rem 0; font-size: 2.4rem; }
ol { padding-left: 1.5rem; color: #425669; }
li { padding: .45rem; border-bottom: 1px solid #dce7ef; }
ul { padding-left: 1.5rem; }
ul li { border-bottom: none; }
a { color: #007569; }
</style>
