package com.neuedu.cloudhospital.modules.base.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.neuedu.cloudhospital.modules.base.entity.SysRole;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SysRoleMapper extends BaseMapper<SysRole> {

    /** 账号拥有的角色码，登录时据此确定当前角色。 */
    @Select("SELECT r.code FROM sys_role r JOIN sys_user_role ur ON ur.role_id = r.id WHERE ur.user_id = #{userId}")
    List<String> selectCodesByUserId(@Param("userId") Long userId);

    @Select("SELECT id FROM sys_role WHERE code = #{code}")
    Long selectIdByCode(@Param("code") String code);
}
