package com.neuedu.cloudhospital.modules.triage.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.neuedu.cloudhospital.shared.dto.RegistrationDTO;
import com.neuedu.cloudhospital.shared.dto.ScheduleDTO;
import com.neuedu.cloudhospital.shared.enums.VisitSlot;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectFactory;

class BookingDialogTest {
    @Test
    void conversationalSelectionDoesNotBookAndDuplicateKeepsItsBusinessError() {
        dialog.remember(1, new BookingDialog.Pending(List.of(choice), null, Instant.MAX));
        assertThat(BookingDialog.command("帮我挂第一个")).isTrue();
        assertThat(BookingDialog.command("不选第一个吧")).isFalse();
        assertThat(send(1, "就选第一个吧。", true)).contains("尚未扣号");
        verifyNoInteractions(service);
        when(assistant.stillAvailable(choice)).thenReturn(true);
        when(service.create("401", "7", true, "triage-confirm-2"))
                .thenThrow(new RegistrationService.Failure(409, 10009, "您已预约该排班"));
        var error = org.junit.jupiter.api.Assertions.assertThrows(InterviewService.Failure.class,
                () -> send(2, "确认挂号", true));
        assertThat(error.status).isEqualTo(409);
        assertThat(error.code).isEqualTo(10009);
        assertThat(error.getMessage()).isEqualTo("您已预约该排班");
    }
    private final BookingDialog dialog = new BookingDialog();
    private final ScheduleAssistant assistant = mock(ScheduleAssistant.class);
    private final RegistrationService service = mock(RegistrationService.class);
    private final ObjectFactory<RegistrationService> registrations = () -> service;
    private final BookingDialog.Option choice = new BookingDialog.Option(
            new ScheduleDTO(401L, 201L, 301L, LocalDate.now().plusDays(1), VisitSlot.MORNING, 2),
            "呼吸内科", "张医生", "上午");

    private String send(long previous, String text, boolean summary) {
        return dialog.respond(7, previous, text, summary, previous + 1, registrations, assistant);
    }

    @Test
    void onlyExplicitConfirmationBooks() {
        assertThat(ScheduleAssistant.isLookup("帮我挂明天上午的呼吸内科")).isTrue();
        dialog.remember(1, new BookingDialog.Pending(List.of(choice), null, Instant.MAX));
        assertThat(send(1, "第一个就行", false)).contains("张医生", "直接挂号");
        assertThat(BookingDialog.command("先不要确认挂号")).isFalse();
        verifyNoInteractions(service);
        when(assistant.stillAvailable(choice)).thenReturn(true);
        when(service.create("401", null, true, "triage-confirm-2"))
                .thenReturn(new RegistrationDTO(10L, 11L, 401L, 12L, null, null));
        assertThat(send(2, "确认挂号", false)).contains("挂号编号：10", "就诊编号：12");
        assertThat(send(3, "确认挂号", false)).contains("重新查号");
        verify(service).create("401", null, true, "triage-confirm-2");
    }

    @Test
    void rejectsMissingExpiredOrUnavailableSelection() {
        dialog.remember(1, new BookingDialog.Pending(List.of(choice), null, Instant.MAX));
        assertThat(send(1, "确认挂号", true)).contains("尚未选择");
        dialog.remember(3, new BookingDialog.Pending(List.of(choice), choice, Instant.EPOCH));
        assertThat(send(3, "确认挂号", true)).contains("重新查号");
        dialog.remember(5, new BookingDialog.Pending(List.of(choice), choice, Instant.MAX));
        assertThat(send(5, "确认挂号", true)).contains("排班已变化");
        verifyNoInteractions(service);
    }
}
