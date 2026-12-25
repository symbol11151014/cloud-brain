package com.neuedu.cloudhospital.modules.triage.encounter.domain;

import com.neuedu.cloudhospital.shared.enums.EncounterStatus;
import com.neuedu.cloudhospital.shared.enums.RegistrationStatus;
import java.util.Objects;

/**
 * 挂号与就诊的合法状态变更。调用方必须在就诊行锁和数据库事务内应用结果。
 */
public record EncounterTransition(
        RegistrationStatus registrationStatus,
        EncounterStatus encounterStatus) {

    public EncounterTransition {
        Objects.requireNonNull(registrationStatus, "registrationStatus");
        Objects.requireNonNull(encounterStatus, "encounterStatus");
    }

    public static EncounterTransition start(
            RegistrationStatus registrationStatus,
            EncounterStatus encounterStatus) {
        if (registrationStatus != RegistrationStatus.BOOKED
                || encounterStatus != EncounterStatus.WAITING) {
            throw new IllegalStateException("Only a booked, waiting encounter can be started");
        }
        return new EncounterTransition(
                RegistrationStatus.CHECKED_IN,
                EncounterStatus.IN_PROGRESS);
    }

    public static EncounterTransition complete(
            RegistrationStatus registrationStatus,
            EncounterStatus encounterStatus) {
        if (registrationStatus != RegistrationStatus.CHECKED_IN
                || encounterStatus != EncounterStatus.IN_PROGRESS) {
            throw new IllegalStateException("Only a checked-in, in-progress encounter can be completed");
        }
        return new EncounterTransition(
                RegistrationStatus.CHECKED_IN,
                EncounterStatus.COMPLETED);
    }
}
