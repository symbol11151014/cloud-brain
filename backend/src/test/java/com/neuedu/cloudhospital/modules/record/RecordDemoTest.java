package com.neuedu.cloudhospital.modules.record;

import com.neuedu.cloudhospital.common.result.*;
import com.neuedu.cloudhospital.modules.record.service.*;
import com.neuedu.cloudhospital.modules.record.dto.RecordModels.*;
import com.neuedu.cloudhospital.modules.record.ai.tool.RecordAI;
import com.neuedu.cloudhospital.shared.api.*;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.enums.*;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.*;
import java.util.*;
import java.util.function.Function;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.config.annotation.*;
import static org.mockito.Mockito.*;

/** 仅限本地空白演示库，打包应用时不包含此入口和联调替身。 */
@EnabledIfEnvironmentVariable(named="T43_DEMO",matches="true")
@EnabledIfEnvironmentVariable(named="DB_URL",matches="jdbc:mysql://127[.]0[.]0[.]1:[0-9]+/t43_demo([?].*)?")
@ActiveProfiles({"record-test","t43-demo"})
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.DEFINED_PORT,properties={
        "RECORD_AI_MODE=mock","hospital.ai.mode=mock","server.address=127.0.0.1","server.port=18043",
        "spring.web.resources.static-locations=file:${T43_WEB:../frontend/dist}/",
        "spring.datasource.url=${DB_URL}","spring.datasource.username=${DB_USERNAME}",
        "spring.datasource.password=${DB_PASSWORD}"})
@Import(RecordDemoTest.LocalOnly.class)
class RecordDemoTest {
    private static final CurrentUserDTO DOCTOR=new CurrentUserDTO(2L,Role.DOCTOR,null,201L);
    @MockitoBean EncounterApi encounters;
    @MockitoBean PatientQueryApi patients;
    @MockitoBean TriageQueryApi triage;
    @MockitoBean DiagnosisQueryApi diagnoses;
    @MockitoBean PrescriptionQueryApi prescriptions;
    @org.springframework.beans.factory.annotation.Autowired Fixtures fixtures;

    @org.springframework.beans.factory.annotation.Autowired Workspace desk;
    @org.springframework.beans.factory.annotation.Autowired RecordService service;
    @org.springframework.test.context.bean.override.mockito.MockitoSpyBean RecordAI ai;

    /** 将演示页面和模拟登录限制在本机端口，方便独立查看病历工作台。 */
    @TestConfiguration
    @Import(Fixtures.class)
    static class LocalOnly implements WebMvcConfigurer {
        public void addViewControllers(ViewControllerRegistry r) {
            r.addViewController("/record").setViewName("forward:/index.html");
        }

        @Bean
        SecurityFilterChain demo(HttpSecurity http) throws Exception {
            return http.csrf(c->c.disable()).authorizeHttpRequests(a->a.anyRequest().authenticated())
                    .addFilterBefore(new OncePerRequestFilter() {
                        protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,
                                FilterChain chain) throws IOException,ServletException {
                            String origin=req.getHeader("Origin");
                            if (!"127.0.0.1:18043".equals(req.getHeader("Host")) ||
                                    (origin!=null && !origin.equals("http://127.0.0.1:18043"))) {
                                res.sendError(403);
                                return;
                            }
                            SecurityContextHolder.getContext().setAuthentication(
                                    new UsernamePasswordAuthenticationToken(DOCTOR,null,List.of()));
                            chain.doFilter(req,res);
                        }
                    },AnonymousAuthenticationFilter.class).build();
        }
    }

    /** 模拟其他组的 HTTP 返回值。病历接口仍调用三组真实服务，数据写入专用演示库。 */
    @RestController
    @org.springframework.context.annotation.Profile("record-test & t43-demo")
    static class Fixtures {
        final Map<Long,String> scenario=new java.util.concurrent.ConcurrentHashMap<>();
        final Set<Long> timeout=java.util.concurrent.ConcurrentHashMap.newKeySet();
        final Set<Long> failComplete=java.util.concurrent.ConcurrentHashMap.newKeySet();
        final Object lock=new Object();

        // 只存在于测试类。每次新建演示就诊，保留此前的归档，避免重置误删数据。
        @GetMapping(value="/record-demo",produces="text/html;charset=UTF-8")
        String controls() {
            return """
             <!doctype html><meta charset="utf-8"><title>三组 · 离线复诊演示</title>
             <style>body{max-width:720px;margin:8vh auto;font:16px/1.7 system-ui;color:#163c46;background:#eff6f5}
             button,a{display:inline-block;border:0;border-radius:8px;background:#12675d;color:white;padding:12px;margin:6px;font:inherit;cursor:pointer}</style>
             <h1>离线复诊演示 · 虚构患者</h1><p>本机测试专用。新开一轮使用新就诊号，历史记录不删除。</p>
             <button onclick="fresh()">新开一轮</button><a id="go" target="_blank">进入工作台</a>
             <p>先填写并复核，再切回这里模拟二组开方。返回病历页尝试归档，随后刷新来源、保存和重新审核。</p>
             <button onclick="change('DRAFT')">新增处方草稿</button><button onclick="change('CONFIRMED')">确认处方</button>
             <button onclick="change('TIMEOUT')">下一次质检超时</button><button onclick="change('FAIL')">下一次完成就诊失败</button>
             <p id="msg"></p>
             <script>
             let id
             function fresh(){id=Date.now();go.href='/record?encounterId='+id;msg.textContent='就诊 '+id+' · 直接挂号，无导诊摘要'}
             async function change(step){const r=await fetch('/record-demo/'+id+'/'+step,{method:'POST'});msg.textContent=await r.text()}
             fresh()
             </script>
             """;
        }
        @PostMapping("/record-demo/{id}/{step}")
        String change(@PathVariable long id,@PathVariable String step) {
            synchronized(lock) {
                if(records.isArchived(id) && !step.equals("FAIL")) return "已归档，请新开一轮";
                switch(step){
                    case "DRAFT","CONFIRMED" -> scenario.put(id,step);
                    case "TIMEOUT" -> timeout.add(id);
                    case "FAIL" -> failComplete.add(id);
                    default -> {return "未知步骤";}
                }
                return "就诊 "+id+" · 已设置 "+step;
            }
        }
        private final EncounterApi visits;
        private final DiagnosisQueryApi dx;
        private final PrescriptionQueryApi rx;
        private final MedicalRecordQueryApi records;
        private final Map<String,Long> completed = new java.util.concurrent.ConcurrentHashMap<>();
        Fixtures(EncounterApi visits,DiagnosisQueryApi dx,PrescriptionQueryApi rx,MedicalRecordQueryApi records) {
            this.visits=visits; this.dx=dx; this.rx=rx; this.records=records;
        }
        private <T> ApiResponse<T> ok(T body) { return new ApiResponse<>(0,"演示",body,"mock"); }
        EncounterDTO encounter(Long id) {
            return new EncounterDTO(id,101L,201L,301L,501L,
                    completed.containsValue(id) ? EncounterStatus.COMPLETED : EncounterStatus.IN_PROGRESS);
        }
        @GetMapping("/api/v1/auth/me") Object me() { return ok(DOCTOR); }
        @GetMapping("/api/v1/encounters/{id}") Object visit(@PathVariable Long id) { return ok(visits.getEncounter(id)); }
        // 只在独立演示中模拟一组的完成接口，状态随演示进程结束清除。
        @PostMapping("/api/v1/encounters/{id}/complete")
        synchronized Object complete(@PathVariable Long id,@RequestHeader("Idempotency-Key") String key) {
            if(failComplete.remove(id)) return org.springframework.http.ResponseEntity.status(503).body(
                    new ApiResponse<>(50001,"演示完成就诊失败，请重试",null,"mock"));
            Long prior=completed.get(key);
            if (key.isBlank() || (prior!=null && !prior.equals(id)) ||
                    (prior==null && (!records.isArchived(id) || rx.hasDrafts(id)))) {
                return org.springframework.http.ResponseEntity.status(409).body(
                        new ApiResponse<>(10009,"请核对归档状态、处方草稿和请求键",null,"mock"));
            }
            completed.put(key,id);
            return visit(id);
        }
        @GetMapping("/api/v1/triage/encounters/{id}/summary")
        @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT) void empty() {}
        @GetMapping("/api/v1/prescriptions/diagnoses") Object diagnoses(@RequestParam Long encounterId) {
            var list=dx.listConfirmedDiagnoses(encounterId);
            return ok(new PageResult<>(list,list.size(),1,100));
        }
        @GetMapping("/api/v1/prescriptions") Object prescriptions(@RequestParam Long encounterId) {
            var list=rx.listConfirmedPrescriptions(encounterId);
            return ok(new PageResult<>(list,list.size(),1,100));
        }
    }

    /** 601 演示有确认处方的就诊，其余编号默认没有处方。等待期间可通过浏览器操作。 */
    @Test
    void serve() throws InterruptedException {
        when(patients.getPatient(101L)).thenReturn(new PatientDTO(101L,"MR-TEST","演示",Gender.UNKNOWN,null));
        when(encounters.getEncounter(anyLong())).thenAnswer(i->fixtures.encounter(i.getArgument(0)));
        // 用进程内的锁模拟同一时刻只有一个写入请求，不验证正式数据库的并发策略。
        Object mutex = fixtures.lock;
        when(encounters.withWriteLock(anyLong(),any())).thenAnswer(i->{
            synchronized (mutex) {
                return i.<Function<EncounterDTO,Object>>getArgument(1).apply(encounters.getEncounter(i.getArgument(0)));
            }
        });
        when(diagnoses.listConfirmedDiagnoses(anyLong())).thenAnswer(i->List.of(
                new DiagnosisDTO(801L,i.getArgument(0),"TEST","模拟诊断",DiagnosisStatus.CONFIRMED)));
        when(prescriptions.hasDrafts(anyLong())).thenAnswer(i->"DRAFT".equals(fixtures.scenario.get(i.getArgument(0,Long.class))));
        when(prescriptions.listConfirmedPrescriptions(anyLong())).thenAnswer(i->{
            long visit=i.getArgument(0);
            if(!"CONFIRMED".equals(fixtures.scenario.getOrDefault(visit,visit==601?"CONFIRMED":"NONE"))) return List.of();
            return List.of(
                new PrescriptionDTO(1001L,visit,201L,801L,PrescriptionStatus.CONFIRMED,List.of(
                        new PrescriptionItemDTO(901L,"模拟药物乙","示例用量","示例频次","演示途径","示例疗程",
                                new java.math.BigDecimal("2.00"),"片")),1,OffsetDateTime.parse("2026-01-02T09:00:00+08:00")));
        });
        doAnswer(i->{
            RecordResult r=i.getArgument(0);
            if(fixtures.timeout.remove(r.summary().encounterId())) throw new RecordFailure(504,60004,"演示模型超时，可人工接管");
            return i.callRealMethod();
        }).when(ai).inspect(any(),any(),anyList(),eq(false));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(DOCTOR,null,List.of()));
        try {
            if(!fixtures.records.isArchived(600L)) {
                var c=new ClinicalInfoDTO(600L,"虚构复诊示例","上次门诊记录","模拟随访记录，待本次核实","模拟检查记录",List.of());
                var content=new Buffer(c,"虚构历史意见，仅供演示",List.of(),List.of());
                int seq=desk.save(600L,new SaveCopy(0,0,content),"sample-save");
                var entry=desk.commit(600L,new Commit(seq,0,desk.source(fixtures.encounter(600L)).digest()),"sample-commit");
                var report=desk.inspect(entry.record(),1,false);
                var reasons=new HashMap<String,String>();
                for(int i=0;i<report.issues().size();i++) reasons.put(""+i,"离线演示确认");
                desk.approve(entry.record(),new Decision(report.batch(),1,reasons),"sample-review");
                service.archive(entry.record().summary().recordId(),new ConfirmRequest(1,true),"sample-archive");
            }
        } finally { SecurityContextHolder.clearContext(); }
        System.out.println("T4-3 demo ready http://127.0.0.1:18043/record-demo");
        new CountDownLatch(1).await(Long.getLong("record.demo.seconds",1800L),TimeUnit.SECONDS);
    }
}
