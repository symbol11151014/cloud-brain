package com.neuedu.cloudhospital.modules.base.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.neuedu.cloudhospital.modules.base.entity.BasePatient;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface BasePatientMapper extends BaseMapper<BasePatient> {

    @Select("SELECT id FROM base_patient WHERE user_id = #{userId}")
    Long selectIdByUserId(@Param("userId") Long userId);

    @Select("SELECT COUNT(*) FROM base_patient WHERE medical_record_no = #{medicalRecordNo}")
    int countByMedicalRecordNo(@Param("medicalRecordNo") String medicalRecordNo);
}
