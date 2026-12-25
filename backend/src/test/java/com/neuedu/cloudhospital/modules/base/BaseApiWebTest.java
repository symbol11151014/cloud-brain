package com.neuedu.cloudhospital.modules.base;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuedu.cloudhospital.common.result.ApiResponses;
import com.neuedu.cloudhospital.modules.base.controller.AuthController;
import com.neuedu.cloudhospital.modules.base.controller.DepartmentController;
import com.neuedu.cloudhospital.modules.base.controller.DoctorController;
import com.neuedu.cloudhospital.modules.base.controller.PatientController;
import com.neuedu.cloudhospital.modules.base.controller.ScheduleController;
import com.neuedu.cloudhospital.modules.base.dto.LoginRequest;
import com.neuedu.cloudhospital.modules.base.service.AuthService;
import com.neuedu.cloudhospital.modules.base.service.DepartmentService;
import com.neuedu.cloudhospital.modules.base.service.DoctorService;
import com.neuedu.cloudhospital.modules.base.service.PatientService;
import com.neuedu.cloudhospital.modules.base.service.ScheduleService;
import com.neuedu.cloudhospital.modules.base.vo.LoginResult;
import com.neuedu.cloudhospital.security.JwtProperties;
import com.neuedu.cloudhospital.security.JwtTokenService;
import com.neuedu.cloudhospital.security.SecurityConfig;
import com.neuedu.cloudhospital.security.SecurityErrorResponders;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.dto.DepartmentDTO;
import com.neuedu.cloudhospital.shared.dto.PatientDTO;
import com.neuedu.cloudhospital.shared.enums.Gender;
import com.neuedu.cloudhospital.shared.enums.Role;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * HTTP 契约层测试：路由、参数校验、统一响应包装、令牌与越权出口。
 * 服务实现用替身，目的只验证“报文形状与状态码是否符合 06-公共接口文档”。
 */
@WebMvcTest(controllers = {AuthController.class, PatientController.class, DoctorController.class,
        DepartmentController.class, ScheduleController.class})
@ActiveProfiles("test")
@Import({SecurityConfig.class, JwtTokenService.class, BaseApiWebTest.SecurityTestConfig.class})
class BaseApiWebTest {

    private static final String TEST_SECRET = "test-only-secret-0123456789abcdef-32bytes";

    @TestConfiguration
    static class SecurityTestConfig {
        @Bean
        JwtProperties jwtProperties() {
            JwtProperties properties = new JwtProperties();
            properties.setIssuer("cloud-hospital");
            properties.setTtlSeconds(3600);
            properties.setSecret(TEST_SECRET);
            return properties;
        }
    }

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    JwtTokenService tokenService;

    @MockitoBean
    AuthService authService;

    @MockitoBean
    PatientService patientService;

    @MockitoBean
    DoctorService doctorService;

    @MockitoBean
    DepartmentService departmentService;

    @MockitoBean
    ScheduleService scheduleService;

    private final CurrentUserDTO patientUser = new CurrentUserDTO(1201L, Role.PATIENT, 101L, null);

    private String tokenOf(Role role, Long patientId, Long doctorId) {
        return tokenService.issue(new CurrentUserDTO(1201L, role, patientId, doctorId));
    }

    @Test
    void loginReturnsContractShapeAndStringIds() throws Exception {
        var result = new LoginResult("mock-token", 3600, patientUser);
        org.mockito.Mockito.when(authService.login(org.mockito.ArgumentMatchers.any(LoginRequest.class)))
                .thenReturn(result);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"demo_patient\",\"password\":\"demo-only\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("操作成功"))
                .andExpect(jsonPath("$.data.accessToken").value("mock-token"))
                .andExpect(jsonPath("$.data.expiresIn").value(3600))
                .andExpect(jsonPath("$.data.user.userId").value("1201"))
                .andExpect(jsonPath("$.data.user.role").value("PATIENT"))
                .andExpect(jsonPath("$.data.user.patientId").value("101"))
                .andExpect(jsonPath("$.data.user.doctorId").doesNotExist())
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    void loginWithBlankPasswordIsParamError() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"demo_patient\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void currentUserWithoutTokenIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(20001))
                .andExpect(jsonPath("$.message").value("未登录或令牌已过期"));
    }

    @Test
    void currentUserWithTokenReturnsIdentity() throws Exception {
        org.mockito.Mockito.when(authService.currentUser()).thenReturn(patientUser);

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + tokenOf(Role.PATIENT, 101L, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value("1201"))
                .andExpect(jsonPath("$.data.patientId").value("101"));
    }

    @Test
    void tamperedTokenIsUnauthorized() throws Exception {
        String token = tokenOf(Role.PATIENT, 101L, null);

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token + "x"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(20001));
    }

    @Test
    void patientDetailRejectsNonNumericId() throws Exception {
        mockMvc.perform(get("/api/v1/patients/abc")
                        .header("Authorization", "Bearer " + tokenOf(Role.DOCTOR, null, 201L)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    void patientDetailReturnsPatient() throws Exception {
        var dto = new PatientDTO(101L, "MR0001", "演示患者", Gender.MALE, LocalDate.of(1998, 3, 12));
        org.mockito.Mockito.when(patientService.detail(org.mockito.ArgumentMatchers.eq(101L),
                org.mockito.ArgumentMatchers.any())).thenReturn(dto);

        mockMvc.perform(get("/api/v1/patients/101")
                        .header("Authorization", "Bearer " + tokenOf(Role.PATIENT, 101L, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.patientId").value("101"))
                .andExpect(jsonPath("$.data.medicalRecordNo").value("MR0001"))
                .andExpect(jsonPath("$.data.gender").value("MALE"))
                .andExpect(jsonPath("$.data.birthDate").value("1998-03-12"));
    }

    @Test
    void departmentsDefaultToFirstPageOfTwenty() throws Exception {
        org.mockito.Mockito.when(departmentService.page(org.mockito.ArgumentMatchers.any()))
                .thenReturn(ApiResponses.page(
                        List.of(new DepartmentDTO(301L, "GP", "全科门诊", "综合门诊")), 1, 1, 20));

        mockMvc.perform(get("/api/v1/departments")
                        .header("Authorization", "Bearer " + tokenOf(Role.PATIENT, 101L, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.records[0].departmentId").value("301"))
                .andExpect(jsonPath("$.data.pageNum").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(20))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    void schedulesWithoutVisitDateIsParamError() throws Exception {
        mockMvc.perform(get("/api/v1/schedules").param("departmentId", "301")
                        .header("Authorization", "Bearer " + tokenOf(Role.PATIENT, 101L, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.message").value("缺少必填参数 visitDate"));
    }

    @Test
    void pageSizeOutOfRangeIsParamError() throws Exception {
        mockMvc.perform(get("/api/v1/departments").param("pageSize", "101")
                        .header("Authorization", "Bearer " + tokenOf(Role.PATIENT, 101L, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }
}
