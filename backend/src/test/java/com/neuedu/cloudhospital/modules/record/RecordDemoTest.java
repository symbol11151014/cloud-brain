package com.neuedu.cloudhospital.modules.record;

import com.neuedu.cloudhospital.common.result.*;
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
        "hospital.ai.mode=mock","server.address=127.0.0.1","server.port=18043",
        "spring.web.resources.static-locations=file:../frontend/dist/",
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

    @RestController
    @org.springframework.context.annotation.Profile("record-test & t43-demo")
    static class Fixtures {
        private final EncounterApi visits;
        private final DiagnosisQueryApi dx;
        private final PrescriptionQueryApi rx;
        Fixtures(EncounterApi visits,DiagnosisQueryApi dx,PrescriptionQueryApi rx) {
            this.visits=visits; this.dx=dx; this.rx=rx;
        }
        private <T> ApiResponse<T> ok(T body) { return new ApiResponse<>(0,"演示",body,"mock"); }
        @GetMapping("/api/v1/auth/me") Object me() { return ok(DOCTOR); }
        @GetMapping("/api/v1/encounters/{id}") Object visit(@PathVariable Long id) { return ok(visits.getEncounter(id)); }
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

    @Test
    void serve() throws InterruptedException {
        when(patients.getPatient(101L)).thenReturn(new PatientDTO(101L,"MR-TEST","演示",Gender.UNKNOWN,null));
        when(encounters.getEncounter(anyLong())).thenAnswer(i->new EncounterDTO(i.getArgument(0),101L,
                201L,301L,501L,EncounterStatus.IN_PROGRESS));
        Object mutex = new Object();
        when(encounters.withWriteLock(anyLong(),any())).thenAnswer(i->{
            synchronized (mutex) {
                return i.<Function<EncounterDTO,Object>>getArgument(1).apply(encounters.getEncounter(i.getArgument(0)));
            }
        });
        when(diagnoses.listConfirmedDiagnoses(anyLong())).thenAnswer(i->List.of(
                new DiagnosisDTO(801L,i.getArgument(0),"TEST","模拟诊断",DiagnosisStatus.CONFIRMED)));
        when(prescriptions.listConfirmedPrescriptions(601L)).thenReturn(List.of(
                new PrescriptionDTO(1001L,601L,201L,801L,PrescriptionStatus.CONFIRMED,List.of(
                        new PrescriptionItemDTO(901L,"模拟药物乙","示例用量","示例频次","演示途径","示例疗程",
                                new java.math.BigDecimal("2.00"),"片")),1,OffsetDateTime.parse("2026-01-02T09:00:00+08:00"))));
        System.out.println("T4-3 demo ready http://127.0.0.1:18043/record?encounterId=601");
        new CountDownLatch(1).await(Long.getLong("record.demo.seconds",1800L),TimeUnit.SECONDS);
    }
}
