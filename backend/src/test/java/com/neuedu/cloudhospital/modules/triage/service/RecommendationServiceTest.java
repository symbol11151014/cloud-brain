package com.neuedu.cloudhospital.modules.triage.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuedu.cloudhospital.shared.api.DoctorQueryApi;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.enums.VisitSlot;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RecommendationServiceTest {
    private final InterviewService interviews = mock(InterviewService.class);
    private final DoctorQueryApi directory = mock(DoctorQueryApi.class);
    private final LocalDate date = LocalDate.now().plusDays(3);

    private RecommendationService service(String answer) {
        when(interviews.summary(1L)).thenReturn(new TriageSummaryDTO(null, "鼻塞", List.of("鼻塞"), "三天", null));
        when(directory.listDepartments()).thenReturn(List.of(new DepartmentDTO(3L, "D", "演示科", "教学")));
        return new RecommendationService(interviews, directory,
                new DeepSeekInterview(new ObjectMapper(), prompt -> answer));
    }

    @Test
    void onlyReturnsKnownDepartments() {
        assertEquals(3L, service("{\"department\":\"演示科\"}").departments(1).get(0).department().departmentId());
        assertTrue(service("{\"department\":null}").departments(1).isEmpty());
        assertEquals(502, assertThrows(InterviewService.Failure.class,
                () -> service("{\"department\":\"虚构科\"}").departments(1)).status);
    }

    @Test
    void checksAuthorizationBeforeDirectory() {
        when(interviews.summary(2L)).thenThrow(new InterviewService.Failure(403, 20003, "拒绝"));
        var api = new RecommendationService(interviews, directory, null);
        assertThrows(InterviewService.Failure.class, () -> api.doctors(2, 3, date));
        assertThrows(InterviewService.Failure.class, () -> api.departments(2));
        verifyNoInteractions(directory);
    }

    @Test
    void filtersAndRefreshesQuota() {
        var api = service("");
        var available = new ScheduleDTO(4L, 5L, 3L, date, VisitSlot.MORNING, 1);
        var full = new ScheduleDTO(4L, 5L, 3L, date, VisitSlot.MORNING, 0);
        var unrelated = new ScheduleDTO(6L, 7L, 3L, date, VisitSlot.MORNING, 1);
        when(directory.listSchedules(3L, date)).thenReturn(List.of(available, unrelated)).thenReturn(List.of(full));
        when(directory.getDoctor(5L)).thenReturn(new DoctorDTO(5L, "甲", 3L, "医师", "教学"));
        when(directory.getDoctor(7L)).thenReturn(new DoctorDTO(7L, "乙", 9L, "医师", "教学"));
        var results = api.doctors(1, 3, date);
        assertEquals(1, results.size());
        assertEquals(available, results.get(0).schedule());
        assertTrue(api.doctors(1, 3, date).isEmpty());
    }
}
