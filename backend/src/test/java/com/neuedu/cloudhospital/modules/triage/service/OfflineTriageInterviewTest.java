package com.neuedu.cloudhospital.modules.triage.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OfflineTriageInterviewTest {
    private final OfflineTriageInterview interview = new OfflineTriageInterview();

    @Test
    void skipsKnownDurationAndDoesNotInventIds() {
        assertTrue(interview.next(List.of("我咳嗽两天了")).reply().contains("其他"));
        var summary = interview.next(List.of("我咳嗽两天了", "没有")).summary().orElseThrow();
        assertEquals("两天", summary.duration());
        assertEquals(List.of("咳嗽"), summary.symptoms());
        assertNull(summary.encounterId());
        assertNull(summary.recommendedDepartmentId());
    }

    @Test
    void followsUpInSeparateTurns() {
        assertTrue(interview.next(List.of("头痛")).reply().contains("多久"));
        assertTrue(interview.next(List.of("头痛", "3小时")).summary().isEmpty());
        var summary = interview.next(List.of("头痛", "3小时", "鼻塞")).summary().orElseThrow();
        assertEquals("3小时", summary.duration());
        assertEquals(List.of("头痛", "鼻塞"), summary.symptoms());
    }

    @Test
    void unknownDurationStaysNull() {
        assertNull(interview.next(List.of("鼻塞", "不清楚", "无")).summary().orElseThrow().duration());
    }

    @Test
    void stopsOnHelpRequest() {
        var turn = interview.next(List.of("鼻塞两天", "转人工"));
        assertTrue(turn.summary().isEmpty());
        assertTrue(turn.reply().contains("人工帮助"));
    }

    @Test
    void remembersDurationBeforeComplaint() {
        var summary = interview.next(List.of("两天", "咳嗽", "没有")).summary().orElseThrow();
        assertEquals("两天", summary.duration());
        assertEquals("咳嗽", summary.chiefComplaint());
    }

    @Test
    void requiresComplaint() {
        assertTrue(interview.next(List.of("两天")).reply().contains("描述"));
        assertThrows(IllegalArgumentException.class, () -> interview.next(List.of(" ")));
    }
}
