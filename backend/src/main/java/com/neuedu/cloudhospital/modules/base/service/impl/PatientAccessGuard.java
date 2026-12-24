package com.neuedu.cloudhospital.modules.base.service.impl;

import com.neuedu.cloudhospital.modules.base.mapper.EncounterRelationMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/**
 * 医生查看患者档案的接诊关系判定（失败即拒绝）。
 *
 * <p>关联关系存放在 base_encounter，由挂号 / 就诊负责人创建：挂号成功即产生
 * {@code WAITING}，开始接诊转 {@code IN_PROGRESS}，完成就诊转 {@code COMPLETED}。
 * <b>只有 IN_PROGRESS（接诊中）才允许医生读取完整患者档案</b>；
 * 候诊阶段（WAITING）走挂号 / 就诊模块的候诊队列，按最小字段集返回必要信息，
 * 本站不再开档案接口；已完结的历史就诊不授予访问权，避免“曾经接诊过一个患者就永久可读”。
 *
 * <p><b>无法校验时一律拒绝</b>（fail-closed）：表不存在、查询异常都返回 false，
 * 由上层抛 403。联调期医生端会因此拿不到档案，这是刻意选择——先保证不越权，
 * 等 base_encounter 建好自然恢复，不需要改代码或重启。
 */
@Component
@Profile({"mysql", "test"})
public class PatientAccessGuard {

    private static final Logger log = LoggerFactory.getLogger(PatientAccessGuard.class);

    private final EncounterRelationMapper relationMapper;

    /** 表缺失时每次请求都会失败，只把原因完整记录一次，避免刷日志。 */
    private volatile boolean degradationLogged;

    public PatientAccessGuard(EncounterRelationMapper relationMapper) {
        this.relationMapper = relationMapper;
    }

    /**
     * @return 仅当存在 IN_PROGRESS（接诊中）的就诊关联时返回 true；其余情况（含无法校验）一律 false
     */
    public boolean doctorHasRelation(Long doctorId, Long patientId) {
        if (doctorId == null || patientId == null) {
            return false;
        }
        try {
            return relationMapper.countInProgressRelation(doctorId, patientId) > 0;
        } catch (DataAccessException ex) {
            if (!isMissingTable(ex)) {
                // 字段名不符等结构性错误同样按拒绝处理，不让错误 schema 变成越权后门
                log.error("校验接诊关系失败，已拒绝医生查看患者档案。doctorId={}, patientId={}", doctorId, patientId, ex);
                return false;
            }
            if (!degradationLogged) {
                degradationLogged = true;
                log.error("base_encounter 不存在，暂时无法校验接诊关系，医生查看患者档案一律拒绝（fail-closed）；"
                        + "建表后自动恢复，无需重启");
            }
            return false;
        }
    }

    private boolean isMissingTable(DataAccessException ex) {
        String message = ex.getMostSpecificCause() == null ? null : ex.getMostSpecificCause().getMessage();
        if (message == null) {
            message = ex.getMessage();
        }
        if (message == null) {
            return false;
        }
        String lower = message.toLowerCase();
        return lower.contains("doesn't exist") || lower.contains("does not exist") || lower.contains("不存在");
    }
}
