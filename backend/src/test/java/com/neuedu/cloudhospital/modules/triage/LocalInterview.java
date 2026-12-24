package com.neuedu.cloudhospital.modules.triage;

import com.neuedu.cloudhospital.config.JsonConfig;
import com.neuedu.cloudhospital.modules.triage.controller.InterviewController;
import com.neuedu.cloudhospital.modules.triage.mapper.InterviewStore;
import com.neuedu.cloudhospital.modules.triage.service.InterviewService;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.enums.Role;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.datasource.embedded.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

@TestConfiguration
@EnableAutoConfiguration
@Import({JsonConfig.class, InterviewController.class, InterviewService.class, InterviewStore.class})
public class LocalInterview {
    public static void main(String[] args) {
        start(8080);
    }

    static ServletWebServerApplicationContext start(int port) {
        return (ServletWebServerApplicationContext) SpringApplication.run(LocalInterview.class,
                "--spring.profiles.active=mysql", "--server.address=127.0.0.1", "--server.port=" + port,
                "--spring.sql.init.mode=never", "--spring.h2.console.enabled=false");
    }

    @Bean
    DataSource localDatabase() {
        return new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2)
                .setName("triage;MODE=MySQL")
                .addScripts("file:../database/triage/001_create_triage_session.sql",
                        "file:../database/triage/002_create_triage_message.sql",
                        "file:../database/triage/003_create_triage_summary.sql").build();
    }

    @Bean
    SecurityFilterChain localOnly(HttpSecurity http) throws Exception {
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(
                        org.springframework.security.config.http.SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a.requestMatchers("/api/v1/triage/sessions/**").authenticated()
                        .anyRequest().denyAll())
                .addFilterBefore((request, response, chain) -> {
                    String header = ((jakarta.servlet.http.HttpServletRequest) request).getHeader("Authorization");
                    if ("Bearer demo-101".equals(header) || "Bearer demo-102".equals(header)) {
                        long id = header.endsWith("101") ? 101 : 102;
                        var user = new CurrentUserDTO(id, Role.PATIENT, id, null);
                        SecurityContextHolder.getContext().setAuthentication(
                                new UsernamePasswordAuthenticationToken(user, null, List.of()));
                    }
                    chain.doFilter(request, response);
                }, AnonymousAuthenticationFilter.class)
                .exceptionHandling(e -> e.authenticationEntryPoint((request, response, error) -> {
                    response.setStatus(401);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write("{\"code\":20001,\"message\":\"请使用联调身份\",\"data\":null,\"traceId\":\""
                            + java.util.UUID.randomUUID() + "\"}");
                })).build();
    }
}
