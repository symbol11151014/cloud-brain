package com.neuedu.cloudhospital.modules.base.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.neuedu.cloudhospital.modules.base.entity.BaseSchedule;
import java.time.LocalDate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface BaseScheduleMapper extends BaseMapper<BaseSchedule> {

    /**
     * 号源扣减：只有 remaining_quota > 0 的那一行会被更新，返回影响行数。
     * 并发抢最后一号时最多一条语句返回 1，其余返回 0。
     */
    @Update("UPDATE base_schedule SET remaining_quota = remaining_quota - 1 "
            + "WHERE id = #{scheduleId} AND remaining_quota > 0")
    int decreaseRemaining(@Param("scheduleId") Long scheduleId);

    /** 号源释放：只有 remaining_quota < quota 时才回补，防止超过总号源。 */
    @Update("UPDATE base_schedule SET remaining_quota = remaining_quota + 1 "
            + "WHERE id = #{scheduleId} AND remaining_quota < quota")
    int increaseRemaining(@Param("scheduleId") Long scheduleId);

    /** 调整总号源：已占用号源数不能超过新的总号源。 */
    @Update("UPDATE base_schedule SET quota = #{quota}, remaining_quota = #{quota} - #{used} "
            + "WHERE id = #{scheduleId} AND #{quota} >= #{used}")
    int updateQuota(@Param("scheduleId") Long scheduleId, @Param("quota") int quota, @Param("used") int used);

    @Select("SELECT COUNT(*) FROM base_schedule WHERE doctor_id = #{doctorId} "
            + "AND visit_date = #{visitDate} AND time_slot = #{timeSlot}")
    int countByDoctorAndSlot(@Param("doctorId") Long doctorId, @Param("visitDate") LocalDate visitDate,
            @Param("timeSlot") String timeSlot);
}
