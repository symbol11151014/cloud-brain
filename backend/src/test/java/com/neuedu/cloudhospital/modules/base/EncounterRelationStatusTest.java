package com.neuedu.cloudhospital.modules.base;

import static org.assertj.core.api.Assertions.assertThat;

import com.neuedu.cloudhospital.modules.base.mapper.EncounterRelationMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * 状态白名单的真库验证（H2 模拟 MySQL）：只有 IN_PROGRESS 授予患者档案访问权。
 *
 * <p>光靠 mock 掉 Mapper 的单元测试守不住 SQL 里的状态集合，所以这里直接跑真 SQL。
 * 候诊（WAITING）由挂号 / 就诊模块的候诊队列返回最小字段集，不走本站档案接口。
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:encounter;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:base/encounter_schema.sql"
})
@ActiveProfiles("mysql")
class EncounterRelationStatusTest {

    @Autowired
    private EncounterRelationMapper relationMapper;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void clearTable() {
        jdbc.update("DELETE FROM base_encounter");
    }

    @Test
    void waitingEncounterDoesNotGrantAccess() {
        insert(9001L, 101L, 201L, "WAITING");

        assertThat(relationMapper.countInProgressRelation(201L, 101L)).isZero();
    }

    @Test
    void inProgressEncounterGrantsAccess() {
        insert(9002L, 101L, 201L, "IN_PROGRESS");

        assertThat(relationMapper.countInProgressRelation(201L, 101L)).isEqualTo(1);
    }

    @Test
    void completedEncounterDoesNotGrantAccess() {
        insert(9003L, 101L, 201L, "COMPLETED");

        assertThat(relationMapper.countInProgressRelation(201L, 101L)).isZero();
    }

    @Test
    void relationIsScopedToDoctorAndPatient() {
        insert(9004L, 101L, 201L, "IN_PROGRESS");

        assertThat(relationMapper.countInProgressRelation(202L, 101L)).isZero();
        assertThat(relationMapper.countInProgressRelation(201L, 102L)).isZero();
    }

    @Test
    void mixedHistoryOnlyCountsTheInProgressOne() {
        insert(9005L, 101L, 201L, "COMPLETED");
        insert(9006L, 101L, 201L, "WAITING");
        insert(9007L, 101L, 201L, "IN_PROGRESS");

        assertThat(relationMapper.countInProgressRelation(201L, 101L)).isEqualTo(1);
    }

    private void insert(Long id, Long patientId, Long doctorId, String status) {
        jdbc.update("INSERT INTO base_encounter (id, patient_id, doctor_id, department_id, status) "
                + "VALUES (?, ?, ?, ?, ?)", id, patientId, doctorId, 301L, status);
    }
}
