package com.neuedu.cloudhospital.modules.triage.service;

import com.neuedu.cloudhospital.shared.api.DoctorQueryApi;
import com.neuedu.cloudhospital.shared.dto.DepartmentDTO;
import com.neuedu.cloudhospital.shared.dto.DoctorDTO;
import com.neuedu.cloudhospital.shared.dto.ScheduleDTO;
import com.neuedu.cloudhospital.modules.triage.service.InterviewService.Failure;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("mysql")
public class RecommendationService {
    public record DepartmentMatch(DepartmentDTO department, String reason) {}
    public record DoctorMatch(DoctorDTO doctor, ScheduleDTO schedule, String reason) {}

    private final InterviewService interviews;
    private final DoctorQueryApi directory;
    private final DeepSeekInterview ai;

    public RecommendationService(InterviewService interviews, DoctorQueryApi directory, DeepSeekInterview ai) {
        this.interviews = interviews;
        this.directory = directory;
        this.ai = ai;
    }

    public List<DepartmentMatch> departments(long id) {
        var summary = interviews.summary(id);
        var departments = directory.listDepartments();
        var saved = departments.stream().filter(d -> d.departmentId().equals(summary.recommendedDepartmentId()))
                .findFirst();
        Map<String, String> catalog = new LinkedHashMap<>();
        for (var dept : departments) catalog.put(dept.name(), dept.description());
        var selection = saved.map(DepartmentDTO::name).or(() -> ai.department(summary.symptoms(), catalog));
        return departments.stream().filter(d -> selection.filter(d.name()::equals).isPresent())
                .map(d -> new DepartmentMatch(d, "根据您描述的" + String.join("、", summary.symptoms())
                        + "匹配到该科室。科室介绍：" + d.description())).toList();
    }

    public List<DoctorMatch> doctors(long id, long department, LocalDate date) {
        var summary = interviews.summary(id);
        if (department <= 0 || date == null) throw new Failure(400, 10001, "请选择科室和日期");
        if (date.isBefore(LocalDate.now(ZoneId.of("Asia/Shanghai")))) return List.of();
        return available(directory, department, date, summary.symptoms());
    }

    static List<DoctorMatch> available(DoctorQueryApi directory, long department, LocalDate date,
                                       List<String> symptoms) {
        var result = new ArrayList<DoctorMatch>();
        Map<Long, DoctorDTO> doctors = new HashMap<>();
        for (var slot : directory.listSchedules(department, date)) {
            if (!date.equals(slot.visitDate()) || !Objects.equals(department, slot.departmentId())
                    || slot.remainingQuota() == null || slot.remainingQuota() <= 0) continue;
            var doctor = doctors.computeIfAbsent(slot.doctorId(), directory::getDoctor);
            if (doctor == null || !Objects.equals(doctor.doctorId(), slot.doctorId())
                    || !Objects.equals(doctor.departmentId(), department)) continue;
            String reason = "所选日期有号，擅长：" + doctor.specialty();
            result.add(new DoctorMatch(doctor, slot, reason));
        }
        result.sort(Comparator.comparing((DoctorMatch m) -> symptoms.stream()
                .noneMatch(m.doctor().specialty()::contains))
                .thenComparing(m -> m.schedule().timeSlot())
                .thenComparing(m -> m.schedule().scheduleId()));
        return result;
    }
}
