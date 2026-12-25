package com.neuedu.cloudhospital.modules.base.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.neuedu.cloudhospital.modules.base.entity.BaseDoctor;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface BaseDoctorMapper extends BaseMapper<BaseDoctor> {

    @Select("SELECT id FROM base_doctor WHERE user_id = #{userId}")
    Long selectIdByUserId(@Param("userId") Long userId);
}
