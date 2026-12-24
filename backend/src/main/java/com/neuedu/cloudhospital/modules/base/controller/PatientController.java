package com.neuedu.cloudhospital.modules.base.controller;

import com.neuedu.cloudhospital.common.result.ApiResponse;
import com.neuedu.cloudhospital.common.result.ApiResponses;
import com.neuedu.cloudhospital.common.util.Ids;
import com.neuedu.cloudhospital.modules.base.service.PatientService;
import com.neuedu.cloudhospital.security.CurrentUsers;
import com.neuedu.cloudhospital.shared.dto.PatientDTO;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** 契约：GET /patients/{id}，本人或存在接诊关系的医生。 */
@RestController
@Profile({"mysql", "test"})
public class PatientController {

    private final PatientService patientService;

    public PatientController(PatientService patientService) {
        this.patientService = patientService;
    }

    @GetMapping("/api/v1/patients/{id}")
    public ApiResponse<PatientDTO> detail(@PathVariable("id") String id) {
        Long patientId = Ids.parse(id, "患者编号");
        return ApiResponses.ok(patientService.detail(patientId, CurrentUsers.current()));
    }
}
